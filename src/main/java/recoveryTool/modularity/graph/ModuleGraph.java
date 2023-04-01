package recoveryTool.modularity.graph;

import recoveryTool.extractor.graph.FileEdge;
import recoveryTool.extractor.graph.FileNode;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

public class ModuleGraph {
    private ModuleGraph() {
        this.nodes = new LinkedList<ModuleNode>();
        this.edges = new LinkedList<ModuleEdge>();
    }

    private static ModuleGraph moduleGraph = null;

    //静态工厂方法
    public static ModuleGraph getInstance() {
        if (moduleGraph == null) {
            moduleGraph = new ModuleGraph();
        }
        return moduleGraph;
    }

    List<ModuleNode> nodes;
    List<ModuleEdge> edges;


    public void setNodes(List<ModuleNode> nodes) {
        this.nodes = nodes;
    }

    public List<ModuleNode> getNodes() {
        return nodes;
    }

    public List<ModuleEdge> getEdges() {
        return edges;
    }

    public void setEdges(List<ModuleEdge> fileEdges) {
        this.edges = fileEdges;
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
            dotString += fromName + " -> " + toName + " " + "[" + "label = " + moduleEdge.getWeight() + "]" + ";\n";
        }

        dotString += "}";

        // 写入.dot文件
        try {
            File file = new File("moduleGraph.dot");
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

            if (c == '\\') {
                capitalizeNext = true;
            } else if (capitalizeNext) {
                sb.append(Character.toUpperCase(c));
                capitalizeNext = false;
            } else if (c == ':') {
                continue;
            } else {
                sb.append(c);
            }
        }

        return sb.toString().replaceAll("[\\u4e00-\\u9fa5]", "");
    }


}

