package recoveryTool.extractor;

import guru.nidi.graphviz.engine.Format;
import guru.nidi.graphviz.engine.Graphviz;
import guru.nidi.graphviz.model.MutableGraph;
import guru.nidi.graphviz.parse.Parser;
import recoveryTool.extractor.graph.FileGraph;
import recoveryTool.extractor.graph.FileNode;

import java.io.*;
import java.util.*;

import static recoveryTool.extractor.graph.FileGraph.CPlus;
import static recoveryTool.extractor.graph.FileGraph.JAVA;

public class FileGraphGenerator {

    private FileGraphGenerator() {
    }

    private static FileGraphGenerator fileGraphGenerator = null;

    //静态工厂方法
    public static FileGraphGenerator getInstance() {
        if (fileGraphGenerator == null) {
            fileGraphGenerator = new FileGraphGenerator();
        }
        return fileGraphGenerator;
    }

    private String projectPath;
    private FileGraph fileGraph;

    public FileGraph getFileGraph() {
        return fileGraph;
    }

    public List<File> getFileList() {
        return fileList;
    }

    private List<File> fileList;

    public FileGraph generateFileGraph(String systemName, String folderPath, String compilePath, int fileType, int k) {
        fileGraph = new FileGraph();
        fileGraph.setSystemName(systemName);
        generateFileGraphNode(folderPath, fileType, k);
        generateFileGraphEdge(fileType, folderPath, compilePath);

        File fileGraphDot = null;
        try {
            fileGraphDot = fileGraph.generateDot();
            MutableGraph fileG = null;
            fileG = new Parser().read(fileGraphDot);
            Graphviz.fromGraph(fileG).render(Format.SVG).toFile(new File("file.svg"));
        } catch (IOException e) {
            e.printStackTrace();
        }
        return fileGraph;
    }

    public void generateFileGraphNode(String folderPath, int fileType, int k) {
        fileGraph.setFileType(fileType);
        int rootListSize = new ArrayList<String>(Arrays.asList(folderPath.split("\\\\"))).size();
        Set<String> pathSet = new HashSet<String>();
        fileList = listFiles(folderPath, fileType, pathSet);
        System.out.println("system contains " + fileList.size() + " files");
        fileGraph.setRootPath(folderPath);
        Map<String, FileNode> nodeMap = new HashMap<String, FileNode>();
        Set<String> firstNameSet = new HashSet<String>();
        for (File file : fileList) {
            try {
                FileNode fileNode = new FileNode(file, folderPath);
                fileNode.setValidLine(countValidLines(file));
                nodeMap.put(file.getAbsolutePath(), fileNode);
                firstNameSet.add(getFirstNameSet(file.getName()).toLowerCase());
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        firstNameSet.remove("main");
        simplifyPathSet(pathSet);
        if (k <= 0) {
            fileGraph.setKForClustering((int) (0.8 * pathSet.size()));
        } else {
            fileGraph.setKForClustering(k);
        }
        fileGraph.setNodes(nodeMap);
    }

    private void simplifyPathSet(Set<String> pathSet) {
        Set<String> canBeDivide = new HashSet<String>();
        Set<String> parentPaths = new HashSet<String>();
        Set<String> removePaths = new HashSet<String>();
        for (String path : pathSet) {
            parentPaths.add(new File(path).getParent());
        }
        pathSet.addAll(parentPaths);

        for (String path : pathSet) {
            File folder = new File(path);
            File[] subFolders = folder.listFiles();
            int subFolderNum = 0, subFileNum = 0;
            for (File subFile : subFolders) {
                if (subFile.isDirectory()) {
                    subFolderNum++;
                } else if (subFile.getName().endsWith(".java") || subFile.getName().endsWith(".c") || subFile.getName().endsWith(".h") || subFile.getName().endsWith(".cpp") || subFile.getName().endsWith(".cc") || subFile.getName().endsWith(".cxx") || subFile.getName().endsWith(".hpp") || subFile.getName().endsWith(".hh") || subFile.getName().endsWith(".hxx")) {
                    subFileNum++;
                }
            }
            if (subFolderNum >= 7 || subFileNum == 0) {
                canBeDivide.add(path);
            }
        }
        removePaths.addAll(canBeDivide);
        for (String path : pathSet) {
            File folder = new File(path);
            File[] subFolders = folder.listFiles();
            boolean isLeaf = true;
            for (File subFile : subFolders) {
                if (subFile.isDirectory() || pathSet.contains(subFile)) {
                    isLeaf = false;
                    break;
                }
            }
            if (!isLeaf) {
                continue;
            }
            if (!canBeDivide.contains(folder.getParent())) {
                removePaths.add(path);
            }
        }
        pathSet.removeAll(removePaths);
    }

    private String getFirstNameSet(String fileName) {
        String[] words = fileName.split("(?<=[a-z])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])|([^a-zA-Z0-9]+)");
        return words[0];
    }

    public void generateFileGraphEdge(int fileType, String folderPath, String compilePath) {
        if (fileType == JAVA) {
            DependencyExtractor.getInstance().getEdgeForJava(folderPath, compilePath);
        } else if (fileType == CPlus) {
            DependencyExtractor.getInstance().getEdgeForCPlus();
        }
    }

    /**
     * 获取指定路径下的所有文件
     *
     * @param folderPath 文件夹路径
     * @return 所有文件
     */
    public List<File> listFiles(String folderPath, int fileType, Set<String> pathSet) {
        List<File> fileList = new ArrayList<File>();
        File folder = new File(folderPath);
        if (folder.isDirectory()) {
            File[] subFolders = folder.listFiles();
            for (File subFolder : subFolders) {
                fileList.addAll(listFiles(subFolder.getAbsolutePath(), fileType, pathSet));
            }
            File[] subFiles = folder.listFiles();
            for (File subFile : subFiles) {
                if (fileType == JAVA) {
                    if (!subFile.isDirectory() && subFile.getName().endsWith(".java")) {
                        fileList.add(subFile);
                        pathSet.add(subFile.getParent());
                    }
                } else if (fileType == CPlus) {
                    if (!subFile.isDirectory() && (subFile.getName().endsWith(".c") || subFile.getName().endsWith(".h") || subFile.getName().endsWith(".cpp") || subFile.getName().endsWith(".cc") || subFile.getName().endsWith(".cxx") || subFile.getName().endsWith(".hpp") || subFile.getName().endsWith(".hh") || subFile.getName().endsWith(".hxx"))) {
                        fileList.add(subFile);
                        pathSet.add(subFile.getParent());
                    }
                }
            }
        }
        return fileList;
    }

    public int countValidLines(File file) throws IOException {

        BufferedReader br = new BufferedReader(new FileReader(file));
        String line;
        int count = 0;
        while ((line = br.readLine()) != null) {
            // 利用正则表达式去掉注释和空格
            String trimmedLine = line.trim().replaceAll("(//.*)|(/\\*.*\\*/)|(\\s+$)", "");
            // 如果去掉注释和空格后的行不为空，则计数器加1
            if (!trimmedLine.isEmpty()) {
                count++;
            }
        }
        br.close();
        return count;
    }


}