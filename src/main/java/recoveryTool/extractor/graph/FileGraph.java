package recoveryTool.extractor.graph;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.List;
import java.util.Map;

public class FileGraph {
    private FileGraph() {
    }

    private static FileGraph fileGraph = null;

    //静态工厂方法
    public static FileGraph getInstance() {
        if (fileGraph == null) {
            fileGraph = new FileGraph();
        }
        return fileGraph;
    }

    public static final int JAVA = 1;
    public static final int CPlus = 2;

    private Map<String, FileNode> nodes;
    private List<FileEdge> edges;
    private String rootPath;
    private int fileType;
    private int KForClustering = -1;
    private String systemName;

    public String getSystemName() {
        return systemName;
    }

    public void setSystemName(String systemName) {
        this.systemName = systemName;
    }

    public int getKForClustering() {
        return KForClustering;
    }

    public void setKForClustering(int KForClustering) {
        this.KForClustering = KForClustering;
    }


    public int getFileType() {
        return fileType;
    }

    public void setFileType(int fileType) {
        this.fileType = fileType;
    }

    public void setRootPath(String rootPath) {
        this.rootPath = rootPath;
    }

    public void setNodes(Map<String, FileNode> nodes) {
        this.nodes = nodes;
    }

    public Map<String, FileNode> getNodes() {
        return nodes;
    }

    public List<FileEdge> getEdges() {
        return edges;
    }

    public void setEdges(List<FileEdge> fileEdges) {
        this.edges = fileEdges;
    }

    public File generateDot() {
        // 生成dot语言格式的字符串
        String dotString = "digraph G {\n";

//        // 添加节点信息
//        for (FileNode fileNode : this.nodes.values()) {
//            String name = toCamelCase(fileNode.getNodeName());
//            dotString += name + ";\n";
//        }

        // 添加边信息
        for (FileEdge fileEdge : this.edges) {
            if (fileEdge.getFromFileNode().getNodeName().equals("ChessAction.java") || fileEdge.getToFileNode().getNodeName().equals("ChessAction.java")) {
                String fromName = toCamelCase(fileEdge.getFromFileNode().getNodeName());
                String toName = toCamelCase(fileEdge.getToFileNode().getNodeName());
                dotString += fromName + " -> " + toName + " " + "[" + "label = " + String.format("%.2f", fileEdge.getWeight()) + "]" + ";\n";
            }
        }

        dotString += "}";

        // 写入.dot文件
        try {
            File file = new File("fileGraph.dot");
            FileWriter fileWriter = new FileWriter(file);
            fileWriter.write(dotString);
            fileWriter.close();
            return file;
        } catch (IOException e) {
            e.printStackTrace();
        }
        return null;
    }

    private String toCamelCase(String str) {
        if (str == null) {
            return null;
        }

        StringBuilder sb = new StringBuilder();
        boolean capitalizeNext = false;

        for (int i = 0; i < str.length(); i++) {
            char c = str.charAt(i);

            if (c == '\\' || c == '-' || c == '_') {
                capitalizeNext = true;
            } else if (capitalizeNext) {
                sb.append(Character.toUpperCase(c));
                capitalizeNext = false;
            } else if (c == '.') {
                if (fileType == JAVA) {
                    break;
                } else if (fileType == CPlus) {
                    capitalizeNext = true;
                }
            } else {
                sb.append(c);
            }
        }

        return sb.toString();
    }
}
