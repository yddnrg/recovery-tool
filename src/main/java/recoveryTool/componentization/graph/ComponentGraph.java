package recoveryTool.componentization.graph;

import recoveryTool.extractor.graph.DependencyType;
import recoveryTool.modularity.graph.ModuleNode;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;

public class ComponentGraph {
    private ComponentGraph() {
        this.nodes = new LinkedList<ComponentNode>();
        this.edges = new LinkedList<ComponentEdge>();
    }

    private static ComponentGraph componentGraph = null;

    //静态工厂方法
    public static ComponentGraph getInstance() {
        if (componentGraph == null) {
            componentGraph = new ComponentGraph();
        }
        return componentGraph;
    }

    private List<ComponentNode> nodes;
    private List<ComponentEdge> edges;


    public void setNodes(List<ComponentNode> nodes) {
        this.nodes = nodes;
    }

    public List<ComponentNode> getNodes() {
        return nodes;
    }

    public List<ComponentEdge> getEdges() {
        return edges;
    }

    public void setEdges(List<ComponentEdge> fileEdges) {
        this.edges = fileEdges;
    }

    public ComponentNode getComponentNodeByModuleNode(ModuleNode targetNode) {
        for (ComponentNode componentNode : this.nodes) {
            for (ModuleNode moduleNode : componentNode.getIncludedModules()) {
                if (moduleNode.equals(targetNode)) {
                    return componentNode;
                }
            }
        }
        return null;
    }


    public File generateDot() {
        // 生成dot语言格式的字符串
        String dotString = "digraph G {\n";

        // 添加节点信息
        for (ComponentNode componentNode : this.nodes) {
            String name = toCamelCase(componentNode.getNodeName());
            dotString += name + ";\n";
        }

        // 添加边信息
        for (ComponentEdge componentEdge : this.edges) {
            String fromName = toCamelCase(componentEdge.getFromComponentNode().getNodeName());
            String toName = toCamelCase(componentEdge.getToComponentNode().getNodeName());
            dotString += fromName + " -> " + toName + " " + "[" + "label = " + String.format("%.2f", componentEdge.getWeight()) + "]" + ";\n";
        }

        dotString += "}";

        // 写入.dot文件
        try {
            File file = new File("componentGraph.dot");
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

    public List<ComponentNode> getDomainNodes() {
        this.sortNode();
        int len = (int) Math.ceil(((double) this.nodes.size()) / 10);

        return new ArrayList(this.nodes.subList(0, len));
    }

    public List<String> getCommonPath(ComponentNode node1, ComponentNode node2) {
        List<String> path1 = node1.getPath(), path2 = node2.getPath(), commonPath = new ArrayList<>();
        int i = 0;
        for (i = 0; i < path1.size() && i < path2.size(); i++) {
            if (!path1.get(i).equals(path2.get(i))) {
                break;
            }
            commonPath.add(path1.get(i));
        }
        return commonPath;
    }

    public void sortNode() {
        this.nodes.sort(new Comparator() {

            @Override
            public int compare(Object o1, Object o2) {
                ComponentNode node1 = (ComponentNode) o1, node2 = (ComponentNode) o2;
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


    public ComponentNode mergeNodes(ComponentNode node1, ComponentNode node2, List<ComponentNode> domainNodes) {
        // 创建一个新的 ModuleNode 对象来表示合并后的节点
        ComponentNode mergedNode = new ComponentNode();
        mergedNode.setNodeName(node1.getNodeName() + "and" + node2.getNodeName());
        mergedNode.setPath(getCommonPath(node1, node2));

        // 合并两个节点的入边和出边列表
        List<ComponentEdge> inEdges = new ArrayList<>();
        inEdges.addAll(node1.getInComponentEdges());
        inEdges.addAll(node2.getInComponentEdges());
        mergedNode.setInComponentEdges(inEdges);

        List<ComponentEdge> outEdges = new ArrayList<>();
        outEdges.addAll(node1.getOutComponentEdges());
        outEdges.addAll(node2.getOutComponentEdges());
        mergedNode.setOutComponentEdges(outEdges);

        mergedNode.setValidLine(node1.getValidLine() + node2.getValidLine());

        // 更新与合并节点相连的边的起点和终点
        for (int i = 0; i < inEdges.size(); i++) {
            ComponentEdge edge = inEdges.get(i);
            if ((edge.getFromComponentNode() == node1 && edge.getToComponentNode() == node2) || (edge.getFromComponentNode() == node2 && edge.getToComponentNode() == node1)) {
                this.edges.remove(edge);
                inEdges.set(i, null);
                continue;
            }

            edge.setToComponentNode(mergedNode);

        }
        for (int i = 0; i < outEdges.size(); i++) {
            ComponentEdge edge = outEdges.get(i);
            if ((edge.getFromComponentNode() == node1 && edge.getToComponentNode() == node2) || (edge.getFromComponentNode() == node2 && edge.getToComponentNode() == node1)) {
                this.edges.remove(edge);
                outEdges.set(i, null);
                continue;
            }

            edge.setFromComponentNode(mergedNode);

        }
        inEdges.removeAll(Collections.singleton(null));
        outEdges.removeAll(Collections.singleton(null));

        if (domainNodes != null) {
            domainNodes.remove(node1);
            domainNodes.add(mergedNode);
        }
        this.nodes.remove(node1);
        this.nodes.remove(node2);
        this.nodes.add(mergedNode);


        // 返回合并后的节点
        return mergedNode;
    }

    public List<ComponentEdge> mergeEdges() {
        // 创建一个新列表来存储合并后的边
        List<ComponentEdge> mergedEdges = new ArrayList<>();

        // 遍历所有边，找到所有起点和终点相同的边
        for (int i = 0; i < edges.size(); i++) {
            ComponentEdge edge1 = edges.get(i);
            if (edge1 == null) continue;
            // 遍历剩余的边，找到所有与当前边起点和终点相同的边
            for (int j = i + 1; j < edges.size(); j++) {
                ComponentEdge edge2 = edges.get(j);
                if (edge2 == null) continue;

                if (edge1.getFromComponentNode() == edge2.getFromComponentNode() && edge1.getToComponentNode() == edge2.getToComponentNode()) {
                    // 创建一个新的 ModuleEdge 对象来表示合并后的边
                    ComponentEdge mergedEdge = new ComponentEdge();
                    mergedEdge.setFromComponentNode(edge1.getFromComponentNode());
                    mergedEdge.setToComponentNode(edge1.getToComponentNode());
                    mergedEdge.setType(new HashMap<>(edge1.getType()));
                    // 合并两条边的 type 字段
                    for (Map.Entry<DependencyType, Integer> entry : edge2.getType().entrySet()) {
                        DependencyType type = entry.getKey();
                        int count = entry.getValue();
                        mergedEdge.getType().put(type, mergedEdge.getType().getOrDefault(type, 0) + count);
                    }
                    // 将合并后的边添加到新列表中
                    mergedEdges.add(mergedEdge);
                    // 删除已合并的边
                    edges.set(i, null);
                    edges.set(j, null);
                }
            }
        }
        edges.addAll(mergedEdges);
        edges.removeAll(Collections.singleton(null));
        // 返回合并后的边列表
        return mergedEdges;
    }
}

