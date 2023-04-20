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
    private FileGraph fileGraph = FileGraph.getInstance();

    public FileGraph getFileGraph() {
        return fileGraph;
    }

    public List<File> getFileList() {
        return fileList;
    }

    private List<File> fileList;

    public void generateFileGraph(String folderPath, String compilePath, int fileType) {
        generateFileGraphNode(folderPath, fileType);
        generateFileGraphEdge(fileType, folderPath, compilePath);

//        File fileGraphDot = null;
//        try {
//            fileGraphDot = fileGraph.generateDot();
//            MutableGraph fileG = null;
//            fileG = new Parser().read(fileGraphDot);
//            Graphviz.fromGraph(fileG).render(Format.PNG).toFile(new File("file.png"));
//        } catch (IOException e) {
//            e.printStackTrace();
//        }
    }

    public void generateFileGraphNode(String folderPath, int fileType) {
        fileGraph.setFileType(fileType);
        int rootListSize = new ArrayList<String>(Arrays.asList(folderPath.split("\\\\"))).size();
        fileList = listFiles(folderPath, fileType);
        fileGraph.setRootPath(folderPath);
        Map<String, FileNode> nodeMap = new HashMap<String, FileNode>();
        for (File file : fileList) {
            try {
                FileNode fileNode = new FileNode(file, folderPath);
                fileNode.setValidLine(countValidLines(file));
                nodeMap.put(file.getAbsolutePath(), fileNode);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        fileGraph.setNodes(nodeMap);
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
    public List<File> listFiles(String folderPath, int fileType) {
        List<File> fileList = new ArrayList<File>();
        File folder = new File(folderPath);
        if (folder.isDirectory()) {
            File[] subFolders = folder.listFiles();
            for (File subFolder : subFolders) {
                fileList.addAll(listFiles(subFolder.getAbsolutePath(), fileType));
            }
            File[] subFiles = folder.listFiles();
            for (File subFile : subFiles) {
                if (fileType == JAVA) {
                    if (!subFile.isDirectory() && subFile.getName().endsWith(".java")) {
                        fileList.add(subFile);
                    }
                } else if (fileType == CPlus) {
                    if (!subFile.isDirectory() && (subFile.getName().endsWith(".c") || subFile.getName().endsWith(".h") || subFile.getName().endsWith(".cpp"))) {
                        fileList.add(subFile);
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