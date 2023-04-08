package recoveryTool.modularity.graph;

import recoveryTool.extractor.graph.DependencyType;
import recoveryTool.extractor.graph.FileEdge;
import recoveryTool.extractor.graph.FileNode;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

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
            dotString += fromName + " -> " + toName + " " + "[" + "label = " + String.format("%.2f", moduleEdge.getWeight()) + "]" + ";\n";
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

    public void sortNode() {
        this.nodes.sort(new Comparator() {

            @Override
            public int compare(Object o1, Object o2) {
                ModuleNode node1 = (ModuleNode) o1, node2 = (ModuleNode) o2;
                int edgeNum1 = node1.getInModuleEdges().size() + node1.getOutModuleEdges().size();
                int edgeNum2 = node2.getInModuleEdges().size() + node2.getOutModuleEdges().size();
                if (edgeNum1 == edgeNum2) {
                    return 0;
                }
                return edgeNum1 < edgeNum2 ? 1 : -1;
            }
        });
    }

    public List<ModuleNode> getAloneNode() {
        List<ModuleNode> ans = new ArrayList<ModuleNode>();
        for (ModuleNode node : this.nodes) {
            if (node.getOutModuleEdges().isEmpty() && node.getInModuleEdges().isEmpty()) {
                ans.add(node);
            }
        }
        return ans;
    }

    public ModuleNode mergeNodes(ModuleNode node1, ModuleNode node2) {
        // 创建一个新的 ModuleNode 对象来表示合并后的节点
        ModuleNode mergedNode = new ModuleNode();
        mergedNode.setNodeName(node1.getNodeName() + "+" + node2.getNodeName());

        // 合并两个节点的入边和出边列表
        List<ModuleEdge> inEdges = new ArrayList<>();
        inEdges.addAll(node1.getInModuleEdges());
        inEdges.addAll(node2.getInModuleEdges());
        mergedNode.setInModuleEdges(inEdges);

        List<ModuleEdge> outEdges = new ArrayList<>();
        outEdges.addAll(node1.getOutModuleEdges());
        outEdges.addAll(node2.getOutModuleEdges());
        mergedNode.setOutModuleEdges(outEdges);

        mergedNode.setValidLine(node1.getValidLine() + node2.getValidLine());

        // 更新与合并节点相连的边的起点和终点
        for (ModuleEdge edge : inEdges) {
            if ((edge.getFromModuleNode() == node1 && edge.getToModuleNode() == node2) || (edge.getFromModuleNode() == node2 && edge.getToModuleNode() == node1)) {
                inEdges.remove(edge);
                this.edges.remove(edge);
                continue;
            }
            if (edge.getFromModuleNode() == node1 || edge.getFromModuleNode() == node2) {
                edge.setToModuleNode(mergedNode);
            }
        }
        for (ModuleEdge edge : outEdges) {
            if ((edge.getFromModuleNode() == node1 && edge.getToModuleNode() == node2) || (edge.getFromModuleNode() == node2 && edge.getToModuleNode() == node1)) {
                outEdges.remove(edge);
                this.edges.remove(edge);
                continue;
            }
            if (edge.getToModuleNode() == node1 || edge.getToModuleNode() == node2) {
                edge.setFromModuleNode(mergedNode);
            }
        }

        this.nodes.remove(node1);
        this.nodes.remove(node2);
        this.nodes.add(mergedNode);
        // 返回合并后的节点
        return mergedNode;
    }

    public List<ModuleEdge> mergeEdges() {
        // 创建一个新列表来存储合并后的边
        List<ModuleEdge> mergedEdges = new ArrayList<>();

        // 遍历所有边，找到所有起点和终点相同的边
        for (int i = 0; i < edges.size(); i++) {
            ModuleEdge edge1 = edges.get(i);
            if (edge1 == null) continue;

            // 创建一个新的 ModuleEdge 对象来表示合并后的边
            ModuleEdge mergedEdge = new ModuleEdge();
            mergedEdge.setFromModuleNode(edge1.getFromModuleNode());
            mergedEdge.setToModuleNode(edge1.getToModuleNode());
            mergedEdge.setType(new HashMap<>(edge1.getType()));

            // 遍历剩余的边，找到所有与当前边起点和终点相同的边
            for (int j = i + 1; j < edges.size(); j++) {
                ModuleEdge edge2 = edges.get(j);
                if (edge2 == null) continue;

                if (edge1.getFromModuleNode() == edge2.getFromModuleNode() && edge1.getToModuleNode() == edge2.getToModuleNode()) {
                    // 合并两条边的 type 字段
                    for (Map.Entry<DependencyType, Integer> entry : edge2.getType().entrySet()) {
                        DependencyType type = entry.getKey();
                        int count = entry.getValue();
                        mergedEdge.getType().put(type, mergedEdge.getType().getOrDefault(type, 0) + count);
                    }
                    // 删除已合并的边
                    edges.set(j, null);
                }
            }

            // 将合并后的边添加到新列表中
            mergedEdges.add(mergedEdge);
        }
        edges.addAll(mergedEdges);
        dfsOpen(null, null, null, null, false);
        // 返回合并后的边列表
        return mergedEdges;
    }

    public boolean existEdge(ModuleNode from, ModuleNode to) {
        for (ModuleEdge edge : from.getOutModuleEdges()) {
            if (edge.getToModuleNode() == to) {
                return true;
            }
        }
        return false;
    }

    public List<ModuleNode> findCircleNodes() {
        Set<ModuleNode> visited = new HashSet<ModuleNode>();
        List<ModuleNode> circle = new LinkedList<ModuleNode>();
        // 使用深度优先搜索算法寻找图中的环结构
        for (ModuleNode node : nodes) {
            if (!visited.contains(node)) {
                dfsClose(node, null, visited, circle, false);
                if (!circle.isEmpty()) {
                    return circle;
                }
            }
        }
        return null;
    }

    private void dfsClose(ModuleNode node, ModuleNode parent, Set<ModuleNode> visited, List<ModuleNode> circle, boolean over) {
        visited.add(node);
        circle.add(node);
        for (ModuleEdge edge : node.getOutModuleEdges()) {
            ModuleNode next = edge.getToModuleNode();
            if (next == parent) continue;
            if (visited.contains(next) && circle.contains(next)) {
                // 找到一个环结构
                List<ModuleNode> tmp = circle.subList(circle.indexOf(next), circle.size());
                circle = tmp;
                over = true;
                return;
            } else if (!visited.contains(next)) {
                dfsClose(next, node, visited, circle, over);
            }
            if (over) {
                return;
            }
        }
        circle.remove(node);
    }

    private void dfsOpen(ModuleNode node1, ModuleNode node2, Set<ModuleNode> visited, List<ModuleNode> circle, boolean over) {
        visited.add(node1);
        circle.add(node1);
        for (ModuleEdge edge : node1.getOutModuleEdges()) {
            ModuleNode next = edge.getToModuleNode();
            if (node2.equals(next)) {
                // 找到一个开环结构
                return;
            } else if (!visited.contains(next)) {
                dfsOpen(next, node2, visited, circle, over);
            }
            if (over) {
                return;
            }
        }
        circle.remove(node1);
    }
}

