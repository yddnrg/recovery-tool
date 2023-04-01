package recoveryTool.extractor;

import recoveryTool.extractor.graph.FileGraph;
import recoveryTool.extractor.graph.FileNode;

import java.io.*;
import java.util.*;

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

    public void generateFileGraphNode(String folderPath) throws IOException {
        int rootListSize = new ArrayList<String>(Arrays.asList(folderPath.split("\\\\"))).size();
        fileList = listFiles(folderPath);
        fileGraph.setRootPath(folderPath);
        Map<String, FileNode> nodeMap = new HashMap<String, FileNode>();

        for (File file : fileList) {
            FileNode fileNode = new FileNode(file, folderPath);
            fileNode.setValidLine(countValidLines(file));
            nodeMap.put(file.getAbsolutePath(), fileNode);
        }

        fileGraph.setNodes(nodeMap);
    }

    public void generateFileGraphEdge(String folderPath) {
        DependencyExtractor.getInstance().getEdge();
        CompileExtractor.getInstance().getEdge();
        DirExtractor.getInstance().getEdge();
    }

    /**
     * 获取指定路径下的所有文件
     *
     * @param folderPath 文件夹路径
     * @return 所有文件
     */
    public List<File> listFiles(String folderPath) {
        List<File> fileList = new ArrayList<File>();
        File folder = new File(folderPath);
        if (folder.isDirectory()) {
            File[] subFolders = folder.listFiles();
            for (File subFolder : subFolders) {
                fileList.addAll(listFiles(subFolder.getAbsolutePath()));
            }
            File[] subFiles = folder.listFiles();
            for (File subFile : subFiles) {
                if (!subFile.isDirectory() && subFile.getName().endsWith(".java")) {
                    fileList.add(subFile);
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