package recoveryTool.modularity.graph;

import com.kitfox.svg.A;
import recoveryTool.extractor.graph.DependencyType;
import recoveryTool.extractor.graph.FileEdge;
import recoveryTool.extractor.graph.FileNode;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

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

    private List<ModuleNode> nodes;
    private List<ModuleEdge> edges;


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

    public List<ModuleNode> getAloneNode() {
        List<ModuleNode> ans = new ArrayList<ModuleNode>();
        for (ModuleNode node : this.nodes) {
            if (node.getOutModuleEdges().isEmpty() && node.getInModuleEdges().isEmpty()) {
                ans.add(node);
            }
        }
        return ans;
    }

    public List<String> getCommonPath(ModuleNode node1, ModuleNode node2) {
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

    public ModuleNode mergeNodes(ModuleNode node1, ModuleNode node2, List<ModuleNode> domainNodes) {
        // 创建一个新的 ModuleNode 对象来表示合并后的节点
        ModuleNode mergedNode = new ModuleNode();
        mergedNode.setNodeName(node1.getNodeName() + "and" + node2.getNodeName());
        mergedNode.setPath(getCommonPath(node1, node2));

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
        for (int i = 0; i < inEdges.size(); i++) {
            ModuleEdge edge = inEdges.get(i);
            if ((edge.getFromModuleNode() == node1 && edge.getToModuleNode() == node2) || (edge.getFromModuleNode() == node2 && edge.getToModuleNode() == node1)) {
                this.edges.remove(edge);
                inEdges.set(i, null);
                continue;
            }

            edge.setToModuleNode(mergedNode);

        }
        for (int i = 0; i < outEdges.size(); i++) {
            ModuleEdge edge = outEdges.get(i);
            if ((edge.getFromModuleNode() == node1 && edge.getToModuleNode() == node2) || (edge.getFromModuleNode() == node2 && edge.getToModuleNode() == node1)) {
                this.edges.remove(edge);
                outEdges.set(i, null);
                continue;
            }

            edge.setFromModuleNode(mergedNode);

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

    public List<ModuleEdge> mergeEdges() {
        // 创建一个新列表来存储合并后的边
        List<ModuleEdge> mergedEdges = new ArrayList<>();

        // 遍历所有边，找到所有起点和终点相同的边
        for (int i = 0; i < edges.size(); i++) {
            ModuleEdge edge1 = edges.get(i);
            if (edge1 == null) continue;
            // 遍历剩余的边，找到所有与当前边起点和终点相同的边
            for (int j = i + 1; j < edges.size(); j++) {
                ModuleEdge edge2 = edges.get(j);
                if (edge2 == null) continue;

                if (edge1.getFromModuleNode() == edge2.getFromModuleNode() && edge1.getToModuleNode() == edge2.getToModuleNode()) {
                    // 创建一个新的 ModuleEdge 对象来表示合并后的边
                    ModuleEdge mergedEdge = new ModuleEdge();
                    mergedEdge.setFromModuleNode(edge1.getFromModuleNode());
                    mergedEdge.setToModuleNode(edge1.getToModuleNode());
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

    public boolean existEdge(ModuleNode from, ModuleNode to) {
        for (ModuleEdge edge : from.getOutModuleEdges()) {
            if (edge.getToModuleNode() == to) {
                return true;
            }
        }
        return false;
    }

    public List<ModuleNode> findCloseCircleNodes(List<ModuleNode> domainNodes) {
        Set<ModuleNode> visited = new HashSet<ModuleNode>();
        List<ModuleNode> circle = new LinkedList<ModuleNode>();
        // 使用深度优先搜索算法寻找图中的环结构
        for (ModuleNode node : nodes) {
            if (!visited.contains(node)) {
                dfsClose(node, null, visited, circle);
                boolean haveDomainNode = false;
                for (ModuleNode domainNode : domainNodes) {
                    if (circle.contains(domainNode)) {
                        haveDomainNode = true;
                        break;
                    }
                }
                if (!circle.isEmpty() && haveDomainNode) {
                    return circle;
                }
            }
        }
        return null;
    }


    public List<ModuleNode> findOpenCircleNodes(List<ModuleNode> domainNodes) {

        for (ModuleNode node : nodes) {
            if (domainNodes.contains(node)) {
                for (int i = 0; i < node.getOutModuleEdges().size(); i++) {
                    for (int j = i + 1; j < node.getOutModuleEdges().size(); j++) {
                        ModuleNode B = node.getOutModuleEdges().get(i).getToModuleNode();
                        ModuleNode C = node.getOutModuleEdges().get(j).getToModuleNode();
                        if (!B.equals(C)) {
                            Set<ModuleNode> visited = new HashSet<>();
                            Stack<ModuleNode> stack = new Stack<>();
                            List<ModuleNode> path = null;


                            path = dfsOpen(B, C, visited, stack);
                            visited.clear();
                            if (path == null) {
                                dfsOpen(C, B, visited, stack);
                                visited.clear();
                            }

                            if (path != null) {
                                path.add(node);
                                return path;
                            }

                        }
                    }
                }
            }
        }
        return null;
    }

    private boolean dfsClose(ModuleNode node, ModuleNode parent, Set<ModuleNode> visited, List<ModuleNode> circle) {
        boolean over = false;
        visited.add(node);
        circle.add(node);
        for (ModuleEdge edge : node.getOutModuleEdges()) {
            ModuleNode next = edge.getToModuleNode();
            if (next == parent) continue;
            if (visited.contains(next) && circle.contains(next)) {
                // 找到一个环结构
                List<ModuleNode> tmp = circle.subList(circle.indexOf(next), circle.size());
                circle = tmp;
                return true;
            } else if (!visited.contains(next)) {
                over = dfsClose(next, node, visited, circle);
            }
            if (over) {
                return true;
            }
        }
        circle.remove(node);
        return false;
    }


    private void dfsTransitive(ModuleNode start, ModuleNode end, Set<ModuleNode> visited, Set<ModuleNode> commonNodes, Stack<ModuleNode> stack, Map<ModuleNode, List<List<ModuleNode>>> paths) {
        stack.push(start);
        if (start == end) {
            commonNodes.add(start);
            List<ModuleNode> path = new ArrayList<>(stack);
            paths.computeIfAbsent(start, k -> new ArrayList<>()).add(path);
        }
        visited.add(start);
        for (ModuleEdge edge : start.getOutModuleEdges()) {
            ModuleNode next = edge.getToModuleNode();
            if (!visited.contains(next)) {
                dfsTransitive(next, end, visited, commonNodes, stack, paths);
            }
        }
        stack.pop();
    }

    private List<ModuleNode> dfsOpen(ModuleNode start, ModuleNode end, Set<ModuleNode> visited, Stack<ModuleNode> stack) {
        stack.push(start);
        if (start == end) {
            return new ArrayList<>(stack);
        }
        visited.add(start);
        for (ModuleEdge edge : start.getOutModuleEdges()) {
            ModuleNode next = edge.getToModuleNode();
            if (!visited.contains(next)) {
                return dfsOpen(next, end, visited, stack);
            }
        }
        stack.pop();
        return null;
    }

    public void getEndNodes(ModuleNode start, Set<ModuleNode> visited, Set<ModuleNode> endNodes) {
        visited.add(start);
        if (start.getOutModuleEdges().isEmpty()) {
            endNodes.add(start);
        }
        for (ModuleEdge edge : start.getOutModuleEdges()) {
            ModuleNode next = edge.getToModuleNode();
            if (!visited.contains(next)) {
                getEndNodes(next, visited, endNodes);
            }
        }
    }

    public List<ModuleNode> findTransitiveCircle(List<ModuleNode> domainNodes) {

        for (ModuleNode node : nodes) {
            if (domainNodes.contains(node)) {
                for (int i = 0; i < node.getOutModuleEdges().size(); i++) {
                    for (int j = i + 1; j < node.getOutModuleEdges().size(); j++) {
                        ModuleNode B = node.getOutModuleEdges().get(i).getToModuleNode();
                        ModuleNode C = node.getOutModuleEdges().get(j).getToModuleNode();
                        if (!B.equals(C)) {
                            Set<ModuleNode> visited = new HashSet<>();
                            Set<ModuleNode> commonNodes = new HashSet<>();
                            Stack<ModuleNode> stack = new Stack<>();
                            Map<ModuleNode, List<List<ModuleNode>>> paths = new HashMap<>();
                            Set<ModuleNode> endNodesB = new HashSet<>();

                            getEndNodes(B, visited, endNodesB);
                            visited.clear();
                            Set<ModuleNode> endNodesC = new HashSet<>();
                            getEndNodes(C, visited, endNodesC);
                            visited.clear();
                            endNodesB.retainAll(endNodesC);

                            for (ModuleNode endNode : endNodesB) {
                                dfsTransitive(B, endNode, visited, commonNodes, stack, paths);
                                visited.clear();
                                dfsTransitive(C, endNode, visited, commonNodes, stack, paths);
                                visited.clear();
                                if (!commonNodes.isEmpty()) {
                                    List<ModuleNode> circle = new ArrayList<>();
                                    circle.add(node);
                                    for (ModuleNode commonNode : commonNodes) {
                                        for (List<ModuleNode> path : paths.get(commonNode)) {
                                            for (ModuleNode pathNode : path) {
                                                if (!circle.contains(pathNode)) {
                                                    circle.add(pathNode);
                                                }
                                            }
                                        }
                                    }
                                    return circle;
                                }
                            }
                        }
                    }
                }
            }
        }
        return null;
    }
}

