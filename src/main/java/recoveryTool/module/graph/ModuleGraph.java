package recoveryTool.module.graph;


import recoveryTool.extractor.graph.FileNode;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;

import static recoveryTool.extractor.graph.FileGraph.CPlus;
import static recoveryTool.extractor.graph.FileGraph.JAVA;


public class ModuleGraph {
    public ModuleGraph() {
        this.nodes = new LinkedList<ModuleNode>();
        this.edges = new LinkedList<ModuleEdge>();
    }

    private List<ModuleNode> nodes;
    private List<ModuleEdge> edges;
    private int fileType;
    private int KForClustering = -1;
    private String systemName;
    private String resultFolder = null;

    public String getResultFolder() {
        return resultFolder;
    }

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

    public List<ModuleNode> getNodes() {
        return nodes;
    }

    public List<ModuleEdge> getEdges() {
        return edges;
    }

    public ModuleNode getModuleNodeByFileNode(FileNode targetNode) {
        for (ModuleNode moduleNode : this.nodes) {
            for (FileNode fileNode : moduleNode.getIncludedFiles()) {
                if (fileNode.equals(targetNode)) {
                    return moduleNode;
                }
            }
        }
        return null;
    }


    public File generateDot() {
        if (resultFolder == null) {
            File folder = new File("result");
            folder.mkdir();
            resultFolder = folder.getAbsolutePath();
        }
        // 生成dot语言格式的字符串
        String dotString = "digraph G {\n";

        // 添加节点信息
        for (ModuleNode moduleNode : this.nodes) {
            String name = toCamelCase(moduleNode.getNodeName());
            dotString += name + ";\n";
        }

        // 添加边信息
        for (ModuleEdge moduleEdge : this.edges) {
            String fromName = toCamelCase(moduleEdge.getFromModuleNode().getNodeName());
            String toName = toCamelCase(moduleEdge.getToModuleNode().getNodeName());
            dotString += fromName + " -> " + toName + " " + "[" + "label = " + String.format("%.2f", moduleEdge.getWeight()) + "]" + ";\n";
        }

        dotString += "}";

        // 写入.dot文件
        try {
            File file = new File(resultFolder + "\\moduleGraph.dot");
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
            } else if (c == ':') {
                continue;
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

        return sb.toString().replaceAll("[\\u4e00-\\u9fa5]", "");
    }

    public List<ModuleNode> getDomainNodes() {
        this.sortNode();
        int len = (int) Math.ceil(((double) this.nodes.size()) / 10);

        return new ArrayList(this.nodes.subList(0, len));
    }

    public void sortNode() {
        this.nodes.sort(new Comparator() {

            @Override
            public int compare(Object o1, Object o2) {
                ModuleNode node1 = (ModuleNode) o1, node2 = (ModuleNode) o2;
                BigDecimal edgeNum1 = new BigDecimal(node1.getWeight()), edgeNum2 = new BigDecimal(node2.getWeight());

                if (edgeNum1.compareTo(edgeNum2) == 0) {
                    if (node1.getValidLine() == node2.getValidLine()) {
                        return 0;
                    }
                    return node1.getValidLine() < node2.getValidLine() ? 1 : -1;
                }
                return edgeNum1.compareTo(edgeNum2) < 0 ? 1 : -1;
            }
        });
    }

}

