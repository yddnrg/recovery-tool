package recoveryTool.component.graph;

import recoveryTool.extractor.graph.DependencyType;
import recoveryTool.extractor.graph.FileEdge;
import recoveryTool.extractor.graph.FileNode;
import recoveryTool.module.graph.ModuleEdge;
import recoveryTool.module.graph.ModuleNode;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;

import org.jdom2.Document;
import org.jdom2.Element;
import org.jdom2.output.Format;
import org.jdom2.output.XMLOutputter;

import static recoveryTool.extractor.graph.FileGraph.CPlus;
import static recoveryTool.extractor.graph.FileGraph.JAVA;

public class ComponentGraph {
    public ComponentGraph() {
        this.nodes = new LinkedList<ComponentNode>();
        this.edges = new LinkedList<ComponentEdge>();
    }

    public ComponentGraph(ComponentGraph componentGraphForSpectralCluster) {
        List<ComponentNode> newNodes = new LinkedList<ComponentNode>();
        List<ComponentEdge> newEdges = new LinkedList<ComponentEdge>();
        for (ComponentNode node : componentGraphForSpectralCluster.getNodes()) {
            newNodes.add(new ComponentNode(node));
        }
        for (ComponentEdge edge : componentGraphForSpectralCluster.getEdges()) {
            newEdges.add(new ComponentEdge(edge));
        }
        for (ComponentNode newNode : newNodes) {
            List<ComponentEdge> newInEdges = new ArrayList<ComponentEdge>();
            List<ComponentEdge> newOutEdges = new ArrayList<ComponentEdge>();
            for (ComponentEdge oldInEdge : newNode.getInComponentEdges()) {
                int id = componentGraphForSpectralCluster.getEdges().indexOf(oldInEdge);
                ComponentEdge newEdge = newEdges.get(id);
                newInEdges.add(newEdge);
            }
            for (ComponentEdge oldOutEdge : newNode.getOutComponentEdges()) {
                int id = componentGraphForSpectralCluster.getEdges().indexOf(oldOutEdge);
                ComponentEdge newEdge = newEdges.get(id);
                newOutEdges.add(newEdge);
            }
            newNode.setInComponentEdges(newInEdges);
            newNode.setOutComponentEdges(newOutEdges);
        }
        for (ComponentEdge newEdge : newEdges) {
            int inId = componentGraphForSpectralCluster.getNodes().indexOf(newEdge.getFromComponentNode());
            int outId = componentGraphForSpectralCluster.getNodes().indexOf(newEdge.getToComponentNode());
            newEdge.setFromComponentNode(newNodes.get(inId));
            newEdge.setToComponentNode(newNodes.get(outId));
        }
        this.nodes = newNodes;
        this.edges = newEdges;
        this.hasGetWeightForPreprocess = componentGraphForSpectralCluster.hasGetWeightForPreprocess;
        this.fileType = componentGraphForSpectralCluster.fileType;
        this.KForClustering = componentGraphForSpectralCluster.getKForClustering();
        this.systemName = componentGraphForSpectralCluster.getSystemName();
        this.resultFolder = componentGraphForSpectralCluster.getResultFolder();
    }

    private List<ComponentNode> nodes;
    private List<ComponentEdge> edges;
    private int fileType;
    private int KForClustering = -1;
    private String systemName;
    private boolean hasGetWeightForPreprocess = false;
    private int totalLines = -1;
    private String resultFolder = null;

    public String getResultFolder() {
        return resultFolder;
    }

    public void setResultFolder(String resultFolder) {
        this.resultFolder = resultFolder;
    }

    public int getTotalLines() {
        if (totalLines < 0) {
            int tot = 0;
            for (ComponentNode node : nodes) {
                tot += node.getValidLine();
            }
            totalLines = tot;
        }

        return totalLines;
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

    public void setFileType(int fileType) {
        this.fileType = fileType;
    }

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

    public File generateRSF(String fileName) {
        String rsfString = "";
        for (ComponentNode componentNode : this.nodes) {
            String componentName = componentNode.getNodeName();
            List<FileNode> includedFiles = componentNode.getIncludedFiles();
            for (FileNode fileNode : includedFiles) {
                rsfString += "contain " + componentName + " " + fileNode.getNodeName() + "\n";
            }
        }

        try {
            File file = new File(resultFolder + "\\" + fileName);
            FileWriter fileWriter = new FileWriter(file);
            fileWriter.write(rsfString);
            fileWriter.close();
            return file;
        } catch (IOException e) {
            e.printStackTrace();
        }
        return null;
    }

    public File generateDot(String fileName) {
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
            File file = new File(resultFolder + "\\" + fileName);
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

    public List<ComponentNode> getDomainNodes() {
        this.sortNodeForPreprocess();
        double tot = 0, avg = 0;
        for (ComponentNode node : this.nodes) {
            tot += node.getWeightForPreprocess();
        }
        avg = tot / this.nodes.size();
        int end = 0;
        for (end = 0; end < this.nodes.size() && this.nodes.get(end).getWeightForClustering() > avg * 3; end++) ;


        return new ArrayList(this.nodes.subList(0, end));
    }

    public void sortNodeForPreprocess() {
        this.nodes.sort(new Comparator() {
            @Override
            public int compare(Object o1, Object o2) {
                ComponentNode node1 = (ComponentNode) o1, node2 = (ComponentNode) o2;
                BigDecimal edgeNum1 = BigDecimal.valueOf(node1.getWeightForPreprocess()), edgeNum2 = BigDecimal.valueOf(node2.getWeightForPreprocess());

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

    private void getWeightForClustering() {
        double avgValidLine = 0, avgEdgeNum = 0, varValidLine = 0, varEdgeNum = 0;
        int n = this.nodes.size();
        for (ComponentNode componentNode : this.nodes) {
            avgValidLine += componentNode.getValidLine();
            avgEdgeNum += componentNode.getWeightForPreprocess();
        }
        avgValidLine /= n;
        avgEdgeNum /= n;
        for (ComponentNode componentNode : this.nodes) {
            varValidLine += Math.pow((componentNode.getValidLine() - avgValidLine), 2);
            varEdgeNum += Math.pow((componentNode.getWeightForPreprocess() - avgEdgeNum), 2);
        }
        varValidLine = Math.sqrt(varValidLine / n);
        varEdgeNum = Math.sqrt(varEdgeNum / n);

        for (ComponentNode componentNode : this.nodes) {
            double normalValidLine = (componentNode.getValidLine() - avgValidLine) / varValidLine, normalEdgeNum = (componentNode.getWeightForPreprocess() - avgEdgeNum) / varEdgeNum;
            componentNode.setWeightForClustering((normalValidLine + normalEdgeNum));
        }

        this.hasGetWeightForPreprocess = true;
    }

    public void sortNodeForClustering() {
        getWeightForClustering();

        this.nodes.sort(new Comparator() {
            @Override
            public int compare(Object o1, Object o2) {
                ComponentNode node1 = (ComponentNode) o1, node2 = (ComponentNode) o2;
                BigDecimal edgeNum1 = BigDecimal.valueOf(node1.getWeightForClustering()), edgeNum2 = BigDecimal.valueOf(node2.getWeightForClustering());

                if (edgeNum1.compareTo(edgeNum2) == 0) {
                    return 0;
                }
                return edgeNum1.compareTo(edgeNum2) < 0 ? 1 : -1;
            }
        });
    }


    public ComponentNode mergeNodes(ComponentNode node1, ComponentNode node2) {
        // 创建一个新的 ComponentNode 对象来表示合并后的节点
        ComponentNode mergedNode = new ComponentNode();

        mergedNode.setNodeName(node1.getNodeName());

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

        mergedNode.setIncludedModules(new ArrayList<ModuleNode>());
        mergedNode.getIncludedModules().

                addAll(node1.getIncludedModules());
        mergedNode.getIncludedModules().

                addAll(node2.getIncludedModules());

        // 更新与合并节点相连的边的起点和终点
        for (
                int i = 0; i < inEdges.size(); i++) {
            ComponentEdge edge = inEdges.get(i);
            if ((edge.getFromComponentNode() == node1 && edge.getToComponentNode() == node2) || (edge.getFromComponentNode() == node2 && edge.getToComponentNode() == node1)) {
                this.edges.remove(edge);
                node1.getInComponentEdges().remove(edge);
                node2.getInComponentEdges().remove(edge);
                node1.getOutComponentEdges().remove(edge);
                node2.getOutComponentEdges().remove(edge);
                inEdges.set(i, null);
                continue;
            }
            node1.getInComponentEdges().remove(edge);
            node2.getInComponentEdges().remove(edge);
            edge.setToComponentNode(mergedNode);

        }
        for (
                int i = 0; i < outEdges.size(); i++) {
            ComponentEdge edge = outEdges.get(i);
            if ((edge.getFromComponentNode() == node1 && edge.getToComponentNode() == node2) || (edge.getFromComponentNode() == node2 && edge.getToComponentNode() == node1)) {
                this.edges.remove(edge);
                node1.getInComponentEdges().remove(edge);
                node2.getInComponentEdges().remove(edge);
                node1.getOutComponentEdges().remove(edge);
                node2.getOutComponentEdges().remove(edge);
                outEdges.set(i, null);
                continue;
            }
            node1.getOutComponentEdges().remove(edge);
            node2.getOutComponentEdges().remove(edge);
            edge.setFromComponentNode(mergedNode);

        }
        inEdges.removeAll(Collections.singleton(null));
        outEdges.removeAll(Collections.singleton(null));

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
                    // 创建一个新的 ComponentEdge 对象来表示合并后的边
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

                    ComponentNode from = mergedEdge.getFromComponentNode(), to = mergedEdge.getToComponentNode();
                    // 将合并后的边添加到新列表中
                    mergedEdges.add(mergedEdge);
                    from.getOutComponentEdges().add(mergedEdge);
                    to.getInComponentEdges().add(mergedEdge);
                    // 删除已合并的边
                    mergedEdges.remove(edge1);
                    mergedEdges.remove(edge2);
                    from.getOutComponentEdges().remove(edge1);
                    from.getOutComponentEdges().remove(edge2);
                    to.getInComponentEdges().remove(edge1);
                    to.getInComponentEdges().remove(edge2);
                    edges.set(i, null);
                    edges.set(j, null);
                    edge1 = mergedEdge;
                }
            }
        }
        edges.addAll(mergedEdges);
        edges.removeAll(Collections.singleton(null));
        // 返回合并后的边列表
        return mergedEdges;
    }

    public List<ComponentNode> getAloneNode() {
        List<ComponentNode> ans = new ArrayList<ComponentNode>();
        for (ComponentNode node : this.nodes) {
            if (node.getOutComponentEdges().isEmpty() && node.getInComponentEdges().isEmpty()) {
                ans.add(node);
            }
        }
        return ans;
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


    public boolean existEdge(ComponentNode from, ComponentNode to) {
        for (ComponentEdge edge : from.getOutComponentEdges()) {
            if (edge.getToComponentNode() == to) {
                return true;
            }
        }
        return false;
    }

    public List<ComponentNode> findCloseCircleNodes(List<ComponentNode> domainNodes) {
        Set<ComponentNode> visited = new HashSet<ComponentNode>();
        List<ComponentNode> circle = new LinkedList<ComponentNode>();
        // 使用深度优先搜索算法寻找图中的环结构
        for (ComponentNode node : nodes) {
            if (!visited.contains(node)) {
                dfsClose(node, null, visited, circle);
                boolean haveDomainNode = false;
                for (ComponentNode domainNode : domainNodes) {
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


    public List<ComponentNode> findOpenCircleNodes(List<ComponentNode> domainNodes) {

        for (ComponentNode node : nodes) {
            if (domainNodes.contains(node)) {
                for (int i = 0; i < node.getOutComponentEdges().size(); i++) {
                    for (int j = i + 1; j < node.getOutComponentEdges().size(); j++) {
                        ComponentNode B = node.getOutComponentEdges().get(i).getToComponentNode();
                        ComponentNode C = node.getOutComponentEdges().get(j).getToComponentNode();
                        if (!B.equals(C)) {
                            Set<ComponentNode> visited = new HashSet<>();
                            Stack<ComponentNode> stack = new Stack<>();
                            List<ComponentNode> path = null;


                            path = dfsOpen(B, C, visited, stack);
                            visited.clear();
                            if (path == null) {
                                dfsOpen(C, B, visited, stack);
                                visited.clear();
                            }

                            if (path != null) {
                                boolean containDomain = false;
                                for (ComponentNode pathNode : path) {
                                    if (domainNodes.contains(pathNode)) {
                                        containDomain = true;
                                    }
                                }
                                if (containDomain) {
                                    continue;
                                } else {
                                    return path;
                                }
                            }

                        }
                    }
                }
            }
        }
        return null;
    }

    private boolean dfsClose(ComponentNode node, ComponentNode parent, Set<ComponentNode> visited, List<ComponentNode> circle) {
        boolean over = false;
        visited.add(node);
        circle.add(node);
        for (ComponentEdge edge : node.getOutComponentEdges()) {
            ComponentNode next = edge.getToComponentNode();
            if (next == parent) continue;
            if (visited.contains(next) && circle.contains(next)) {
                // 找到一个环结构
                List<ComponentNode> tmp = circle.subList(circle.indexOf(next), circle.size());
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


    private void dfsTransitive(ComponentNode start, ComponentNode end, Set<ComponentNode> visited, Set<ComponentNode> commonNodes, Stack<ComponentNode> stack, Map<ComponentNode, List<List<ComponentNode>>> paths) {
        stack.push(start);
        if (start == end) {
            commonNodes.add(start);
            List<ComponentNode> path = new ArrayList<>(stack);
            paths.computeIfAbsent(start, k -> new ArrayList<>()).add(path);
        }
        visited.add(start);
        for (ComponentEdge edge : start.getOutComponentEdges()) {
            ComponentNode next = edge.getToComponentNode();
            if (!visited.contains(next)) {
                dfsTransitive(next, end, visited, commonNodes, stack, paths);
            }
        }
        stack.pop();
    }

    private List<ComponentNode> dfsOpen(ComponentNode start, ComponentNode end, Set<ComponentNode> visited, Stack<ComponentNode> stack) {
        stack.push(start);
        if (start == end) {
            return new ArrayList<>(stack);
        }
        visited.add(start);
        for (ComponentEdge edge : start.getOutComponentEdges()) {
            ComponentNode next = edge.getToComponentNode();
            if (!visited.contains(next)) {
                return dfsOpen(next, end, visited, stack);
            }
        }
        stack.pop();
        return null;
    }

    public void getEndNodes(ComponentNode start, Set<ComponentNode> visited, Set<ComponentNode> endNodes) {
        visited.add(start);
        if (start.getOutComponentEdges().isEmpty()) {
            endNodes.add(start);
        }
        for (ComponentEdge edge : start.getOutComponentEdges()) {
            ComponentNode next = edge.getToComponentNode();
            if (!visited.contains(next)) {
                getEndNodes(next, visited, endNodes);
            }
        }
    }

    public List<ComponentNode> findTransitiveCircle(List<ComponentNode> domainNodes) {

        for (ComponentNode node : nodes) {
            if (domainNodes.contains(node)) {
                for (int i = 0; i < node.getOutComponentEdges().size(); i++) {
                    for (int j = i + 1; j < node.getOutComponentEdges().size(); j++) {
                        ComponentNode B = node.getOutComponentEdges().get(i).getToComponentNode();
                        ComponentNode C = node.getOutComponentEdges().get(j).getToComponentNode();
                        if (!B.equals(C)) {
                            Set<ComponentNode> visited = new HashSet<>();
                            Set<ComponentNode> commonNodes = new HashSet<>();
                            Stack<ComponentNode> stack = new Stack<>();
                            Map<ComponentNode, List<List<ComponentNode>>> paths = new HashMap<>();
                            Set<ComponentNode> endNodesB = new HashSet<>();

                            getEndNodes(B, visited, endNodesB);
                            visited.clear();
                            Set<ComponentNode> endNodesC = new HashSet<>();
                            getEndNodes(C, visited, endNodesC);
                            visited.clear();
                            endNodesB.retainAll(endNodesC);

                            for (ComponentNode endNode : endNodesB) {
                                dfsTransitive(B, endNode, visited, commonNodes, stack, paths);
                                visited.clear();
                                dfsTransitive(C, endNode, visited, commonNodes, stack, paths);
                                visited.clear();
                                if (!commonNodes.isEmpty()) {
                                    List<ComponentNode> circle = new ArrayList<>();
                                    for (ComponentNode commonNode : commonNodes) {
                                        for (List<ComponentNode> path : paths.get(commonNode)) {
                                            for (ComponentNode pathNode : path) {
                                                if (!circle.contains(pathNode)) {
                                                    circle.add(pathNode);
                                                }
                                            }
                                        }
                                    }
                                    boolean containDomain = false;
                                    for (ComponentNode pathNode : circle) {
                                        if (domainNodes.contains(pathNode)) {
                                            containDomain = true;
                                        }
                                    }
                                    if (containDomain) {
                                        continue;
                                    } else {
                                        return circle;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return null;
    }

    public void generateXML(String systemName, String fileName) {
        Element root = new Element("system");
        root.setAttribute("name", systemName);
        Document doc = new Document(root);

        for (ComponentNode componentNode : this.getNodes()) {
            Element componentElement = new Element("component");
            componentElement.setAttribute("name", componentNode.getNodeName());
            root.addContent(componentElement);

            for (ModuleNode moduleNode : componentNode.getIncludedModules()) {
                Element moduleElement = new Element("module");
                moduleElement.setAttribute("name", moduleNode.getNodeName());
                componentElement.addContent(moduleElement);
                for (FileNode fileNode : moduleNode.getIncludedFiles()) {

                    Element fileElement = new Element("file");
                    fileElement.setAttribute("name", fileNode.getNodeName());
                    moduleElement.addContent(fileElement);

                    for (FileEdge fileEdge : fileNode.getOutFileEdges()) {
                        Element headerElement = new Element("header");
                        headerElement.setAttribute("name", fileEdge.getToFileNode().getNodeName());
                        fileElement.addContent(headerElement);
                    }
                }

                for (ModuleEdge moduleEdge : moduleNode.getOutModuleEdges()) {
                    Element relationElement = new Element("relation");
                    relationElement.setAttribute("from", moduleEdge.getFromModuleNode().getNodeName());
                    relationElement.setAttribute("to", moduleEdge.getToModuleNode().getNodeName());
                    moduleElement.addContent(relationElement);
                }
            }
            for (ComponentEdge componentEdge : componentNode.getOutComponentEdges()) {
                Element relationElement = new Element("relation");
                relationElement.setAttribute("from", componentEdge.getFromComponentNode().getNodeName());
                relationElement.setAttribute("to", componentEdge.getToComponentNode().getNodeName());
                componentElement.addContent(relationElement);
            }
        }


        XMLOutputter xmlOutputter = new XMLOutputter();
        xmlOutputter.setFormat(Format.getPrettyFormat());
        try {
            xmlOutputter.output(doc, new FileOutputStream(resultFolder + "\\" + fileName));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}

