package recoveryTool.modularity;

import recoveryTool.extractor.graph.DependencyType;
import recoveryTool.extractor.graph.FileEdge;
import recoveryTool.extractor.graph.FileGraph;
import recoveryTool.extractor.graph.FileNode;
import recoveryTool.modularity.graph.ModuleEdge;
import recoveryTool.modularity.graph.ModuleGraph;
import recoveryTool.modularity.graph.ModuleNode;

import java.util.*;

public class ModuleGraphGenerator {

    private ModuleGraphGenerator() {
    }

    private static ModuleGraphGenerator moduleGraphGenerator = null;

    //静态工厂方法
    public static ModuleGraphGenerator getInstance() {
        if (moduleGraphGenerator == null) {
            moduleGraphGenerator = new ModuleGraphGenerator();
        }
        return moduleGraphGenerator;
    }

    private FileGraph fileGraph = FileGraph.getInstance();
    private ModuleGraph moduleGraph = ModuleGraph.getInstance();

    public void generateModuleGraph() {
        //根据文件的目录将文件图聚类
        Map<String, List<FileNode>> dirMap = clusterByPath();
        for (String path : dirMap.keySet()) {
            ModuleNode moduleNode = mergeFileNode(dirMap.get(path));
            moduleNode.setFullPath(path);
            moduleNode.setNodeName(path);
            moduleGraph.getNodes().add(moduleNode);
        }

        //将模块图按照其中的极大联通子图进一步细分,复制数组循环元素，防止死循环
        List<ModuleNode> moduleNodeTemp = new LinkedList<ModuleNode>(moduleGraph.getNodes());
        for (ModuleNode moduleNode : moduleNodeTemp) {
            divideModuleNode(moduleNode);
        }
        //为每个模块构建新边
        for (ModuleNode moduleNode : moduleGraph.getNodes()) {
            getModuleEdge(moduleNode);
        }

        moduleGraph.sortNode();

        preprocess();


    }

    private Map<String, List<FileNode>> clusterByPath() {
        Map<String, List<FileNode>> parentMap = new HashMap<String, List<FileNode>>();
        String parentPath = null;
        for (FileNode fileNode : fileGraph.getNodes().values()) {
            parentPath = fileNode.getParentPath();
            if (parentMap.containsKey(parentPath)) {
                parentMap.get(parentPath).add(fileNode);
            } else {
                List<FileNode> list = new LinkedList<FileNode>();
                list.add(fileNode);
                parentMap.put(parentPath, list);
            }
        }
        return parentMap;
    }

    private ModuleNode mergeFileNode(List<FileNode> fileNodeList) {
        ModuleNode moduleNode = new ModuleNode();
        moduleNode.setIncludedFiles(fileNodeList);
        moduleNode.setPath(fileNodeList.get(0).getPath());
        String relativePath = fileNodeList.get(0).getRelativePath();
        moduleNode.setNodeName(relativePath.substring(0, relativePath.lastIndexOf('\\')));
        for (FileNode fileNode : fileNodeList) {
            int lines = moduleNode.getValidLine() + fileNode.getValidLine();
            moduleNode.setValidLine(lines);
        }
        return moduleNode;
    }

    private void getModuleEdge(ModuleNode moduleNode) {
        List<FileNode> fileNodeList = moduleNode.getIncludedFiles();
        Map<ModuleNode, List<FileEdge>> fromMap = new HashMap<ModuleNode, List<FileEdge>>();//<A，List>List代表A节点指向该模块文件节点的所有入边

        for (FileNode fileNode : fileNodeList) {
            //对于集合中所有顶点的入边，如果他们都来同一个节点A，则将这些边的集合List放进fromMap，记作<A,List>
            for (FileEdge fileEdge : fileNode.getInFileEdges()) {
                FileNode fromFileNode = fileEdge.getFromFileNode();
                ModuleNode fromModuleNode = moduleGraph.getModuleNodeByFileNode(fromFileNode);
                if (fromMap.containsKey(fromModuleNode)) {
                    fromMap.get(fromModuleNode).add(fileEdge);
                } else {
                    List<FileEdge> list = new LinkedList<FileEdge>();
                    list.add(fileEdge);
                    fromMap.put(fromModuleNode, list);
                }
            }
        }

        //将来自同一节点或者指向同一节点的边融合为新的边(moduleEdge)
        ModuleNode toNode = moduleNode;
        for (ModuleNode fromNode : fromMap.keySet()) {
            if (toNode == fromNode) {
                continue;
            }
            ModuleEdge moduleEdge = mergeFileEdge(fromMap.get(fromNode));
            moduleEdge.setFromModuleNode(fromNode);
            moduleEdge.setToModuleNode(toNode);

            toNode.getInModuleEdges().add(moduleEdge);
            fromNode.getOutModuleEdges().add(moduleEdge);
            moduleGraph.getEdges().add(moduleEdge);
        }
    }

    private ModuleEdge mergeFileEdge(List<FileEdge> fileEdgeList) {
        ModuleEdge moduleEdge = new ModuleEdge();
        Map<DependencyType, Integer> typeModule = moduleEdge.getType();
        //遍历每个文件边的依赖关系
        for (FileEdge fileEdge : fileEdgeList) {
            Map<DependencyType, Integer> typeFile = fileEdge.getType();
            for (DependencyType dependency : typeFile.keySet()) {
                //如果存在依赖则累加次数，不存在则加入新依赖
                if (typeModule.containsKey(dependency)) {
                    int value = typeModule.get(dependency);
                    value += typeFile.get(dependency);
                    typeModule.put(dependency, value);
                } else {
                    typeModule.put(dependency, typeFile.get(dependency));
                }
            }
        }
        return moduleEdge;
    }

    private void divideModuleNode(ModuleNode moduleNode) {
        int num = 0;
        String name = moduleNode.getNodeName();
        //获取极大连通子图列表
        List<List<FileNode>> subgraphList = getConnectedNodes(moduleNode.getIncludedFiles());
        //删除原有模块节点与边
        moduleGraph.getNodes().remove(moduleNode);
        for (ModuleEdge moduleEdge : moduleNode.getInModuleEdges()) {
            ModuleNode fromNode = moduleEdge.getFromModuleNode();
            fromNode.getOutModuleEdges().remove(moduleEdge);
            moduleGraph.getEdges().remove(moduleEdge);
        }
        for (ModuleEdge moduleEdge : moduleNode.getOutModuleEdges()) {
            ModuleNode toNode = moduleEdge.getToModuleNode();
            toNode.getInModuleEdges().remove(moduleEdge);
            moduleGraph.getEdges().remove(moduleEdge);
        }
        //聚合极大联通子图为新模块
        for (List<FileNode> subgraph : subgraphList) {
            ModuleNode newModuleNode = mergeFileNode(subgraph);
            newModuleNode.setFullPath(subgraph.get(0).getAbsolutePath());
            newModuleNode.setNodeName(name + num);
            num++;
            moduleGraph.getNodes().add(newModuleNode);
        }
    }

    private void preprocess() {
        List<ModuleNode> domainList = null;
        domainList = moduleGraph.getDomainNodes();
        mergeCouplesNode(domainList);
        mergeCloseCircle(domainList);
        mergeOpenCircle(domainList);
        mergeTransitiveCircle(domainList);


    }


    private List<List<FileNode>> getConnectedNodes(List<FileNode> includedFiles) {
        Set<FileNode> visited = new HashSet<FileNode>();
        List<List<FileNode>> components = new LinkedList<List<FileNode>>();

        for (FileNode node : includedFiles) {
            if (!visited.contains(node)) {
                List<FileNode> component = new LinkedList<FileNode>();
                dfs(node, visited, component, includedFiles);
                if (!component.isEmpty()) {
                    components.add(component);
                }
            }
        }

        return components;
    }

    private void dfs(FileNode node, Set<FileNode> visited, List<FileNode> component, List<FileNode> includedFiles) {
        visited.add(node);
        component.add(node);

        for (FileEdge edge : node.getOutFileEdges()) {
            FileNode nextNode = edge.getToFileNode();
            if (includedFiles.contains(nextNode) && !visited.contains(nextNode)) {
                dfs(nextNode, visited, component, includedFiles);
            }
        }

        for (FileEdge edge : node.getInFileEdges()) {
            FileNode prevNode = edge.getFromFileNode();
            if (includedFiles.contains(prevNode) && !visited.contains(prevNode)) {
                dfs(prevNode, visited, component, includedFiles);
            }
        }
    }

    public void mergeCouplesNode(List<ModuleNode> domainNodes) {
        // 遍历图中的所有边，找到所有存在双向依赖的边
        boolean hasCouples;
        List<ModuleEdge> edges = new ArrayList<>(moduleGraph.getEdges());
        do {
            hasCouples = false;
            for (ModuleEdge edge : edges) {
                if (moduleGraph.getEdges().contains(edge)) {
                    ModuleNode pre = edge.getFromModuleNode();
                    ModuleNode post = edge.getToModuleNode();
                    // 检查是否存在反向依赖边，即双向依赖
                    if (moduleGraph.existEdge(post, pre)) {
                        // 合并两个节点
                        if (domainNodes.contains(pre)) {
                            moduleGraph.mergeNodes(pre, post, domainNodes);
                        } else if (domainNodes.contains(post)) {
                            moduleGraph.mergeNodes(post, pre, domainNodes);
                        } else {
                            moduleGraph.mergeNodes(pre, post, null);
                        }

                        hasCouples = true;
                    }
                }
            }
        } while (hasCouples);
        moduleGraph.mergeEdges();
    }

    public void mergeCloseCircle(List<ModuleNode> domainNodes) {
        // 使用深度优先搜索算法寻找图中的环结构
        List<ModuleNode> circleNodes;
        while ((circleNodes = moduleGraph.findCloseCircleNodes(domainNodes)) != null) {
            boolean containDomain = false;
            int i = 0;
            for (i = 0; i < circleNodes.size(); i++) {
                if (domainNodes.contains(circleNodes.get(i))) {
                    containDomain = true;
                    break;
                }
            }
            if (containDomain) {
                // 定位环中的第一个节点
                int firstId = i;
                ModuleNode firstNodeInCircle = circleNodes.get(firstId);
                // 将环中其余节点都合并至第一个节点中
                for (i = 0; i < circleNodes.size(); i++) {
                    if (i != firstId) {
                        firstNodeInCircle = moduleGraph.mergeNodes(firstNodeInCircle, circleNodes.get(i), domainNodes);
                    }
                }
            }
        }
        moduleGraph.mergeEdges();

    }

    public void mergeOpenCircle(List<ModuleNode> domainNodes) {
        // 使用深度优先搜索算法寻找图中的环结构
        List<ModuleNode> circleNodes;
        while ((circleNodes = moduleGraph.findOpenCircleNodes(domainNodes)) != null) {
            boolean containDomain = false;
            int i = 0;
            for (i = 0; i < circleNodes.size(); i++) {
                if (domainNodes.contains(circleNodes.get(i))) {
                    containDomain = true;
                    break;
                }
            }
            if (containDomain) {
                // 定位环中的第一个节点
                int firstId = i;
                ModuleNode firstNodeInCircle = circleNodes.get(firstId);
                // 将环中其余节点都合并至第一个节点中
                for (i = 0; i < circleNodes.size(); i++) {
                    if (i != firstId) {
                        firstNodeInCircle = moduleGraph.mergeNodes(firstNodeInCircle, circleNodes.get(i), domainNodes);
                    }
                }
            }
        }
        moduleGraph.mergeEdges();

    }

    public void mergeTransitiveCircle(List<ModuleNode> domainNodes) {
        // 使用深度优先搜索算法寻找图中的环结构
        List<ModuleNode> circleNodes;
        while ((circleNodes = moduleGraph.findTransitiveCircle(domainNodes)) != null) {
            boolean containDomain = false;
            int i = 0;
            for (i = 0; i < circleNodes.size(); i++) {
                if (domainNodes.contains(circleNodes.get(i))) {
                    containDomain = true;
                    break;
                }
            }
            if (containDomain) {
                // 定位环中的第一个节点
                int firstId = i;
                ModuleNode firstNodeInCircle = circleNodes.get(firstId);
                // 将环中其余节点都合并至第一个节点中
                for (i = 0; i < circleNodes.size(); i++) {
                    if (i != firstId) {
                        firstNodeInCircle = moduleGraph.mergeNodes(firstNodeInCircle, circleNodes.get(i), domainNodes);
                    }
                }
            }

        }
        moduleGraph.mergeEdges();
    }
}

