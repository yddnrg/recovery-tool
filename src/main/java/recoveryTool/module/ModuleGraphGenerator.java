package recoveryTool.module;

import guru.nidi.graphviz.engine.Format;
import guru.nidi.graphviz.engine.Graphviz;
import guru.nidi.graphviz.model.MutableGraph;
import guru.nidi.graphviz.parse.Parser;
import recoveryTool.extractor.graph.DependencyType;
import recoveryTool.extractor.graph.FileEdge;
import recoveryTool.extractor.graph.FileGraph;
import recoveryTool.extractor.graph.FileNode;
import recoveryTool.module.graph.ModuleEdge;
import recoveryTool.module.graph.ModuleGraph;
import recoveryTool.module.graph.ModuleNode;

import java.beans.JavaBean;
import java.io.File;
import java.io.IOException;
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

    private FileGraph fileGraph;
    private ModuleGraph moduleGraph;

    public ModuleGraph generateModuleGraph(FileGraph fileGraph) {
        moduleGraph = new ModuleGraph();
        this.fileGraph = fileGraph;
        moduleGraph.setSystemName(fileGraph.getSystemName());
        moduleGraph.setFileType(fileGraph.getFileType());
        moduleGraph.setKForClustering(fileGraph.getKForClustering());
        //根据文件的目录将文件图聚类
        Map<String, List<FileNode>> dirMap = clusterByPath();
        for (String path : dirMap.keySet()) {
            ModuleNode moduleNode = createModuleByFileList(dirMap.get(path));
            moduleNode.setFullPath(path);
            moduleGraph.getNodes().add(moduleNode);
        }

        //将模块图按照其中的极大联通子图进一步细分,复制数组循环元素，防止死循环
        List<ModuleNode> moduleNodeTemp = new LinkedList<ModuleNode>(moduleGraph.getNodes());
        for (ModuleNode moduleNode : moduleNodeTemp) {
            divideModuleNode(moduleNode);
        }
        //为每个模块构建新边并设置名字
        for (ModuleNode moduleNode : moduleGraph.getNodes()) {
            getModuleEdge(moduleNode);
            setDefaultName(moduleNode);
        }

        File moduleGraphDot = null;
        try {
            moduleGraphDot = moduleGraph.generateDot();
            MutableGraph moduleG = new Parser().read(moduleGraphDot);
            Graphviz.fromGraph(moduleG).render(Format.SVG).toFile(new File(moduleGraph.getResultFolder() + "\\module.svg"));
        } catch (IOException e) {
            e.printStackTrace();
        }

        justTest();

        return moduleGraph;
    }

    private void justTest() {
        for (ModuleNode moduleNode : moduleGraph.getNodes()) {
            List<String> realDependencyFileName = new ArrayList<>();
            List<String> dependencyFileName = new ArrayList<>();
            for (FileNode fileNode : moduleNode.getIncludedFiles()) {
                dependencyFileName.add(fileNode.getNodeName());
                for (FileEdge toEdge : fileNode.getOutFileEdges()) {
                    realDependencyFileName.add(toEdge.getToFileNode().getNodeName());
                }
                for (FileEdge fromEdge : fileNode.getInFileEdges()) {
                    realDependencyFileName.add(fromEdge.getFromFileNode().getNodeName());
                }
            }
            for (ModuleEdge toEdge : moduleNode.getOutModuleEdges()) {
                ModuleNode toNode = toEdge.getToModuleNode();
                for (FileNode containerNode : toNode.getIncludedFiles()) {
                    dependencyFileName.add(containerNode.getNodeName());
                }
            }
            for (ModuleEdge fromEdge : moduleNode.getInModuleEdges()) {
                ModuleNode fromNode = fromEdge.getFromModuleNode();
                for (FileNode containerNode : fromNode.getIncludedFiles()) {
                    dependencyFileName.add(containerNode.getNodeName());
                }
            }
            for (String name : realDependencyFileName) {
                if (!dependencyFileName.contains(name)) {
                    System.out.println();
                    System.out.println(moduleNode.getNodeName() + " needs " + name);
                }
            }
        }
    }

    private void setDefaultName(ModuleNode moduleNode) {
        FileNode maxLineNode = moduleNode.getIncludedFiles().get(0);
        for (int i = 1; i < moduleNode.getIncludedFiles().size(); i++) {
            FileNode FileNode = moduleNode.getIncludedFiles().get(i);
            if (moduleNode.getValidLine() > maxLineNode.getValidLine()) {
                maxLineNode = FileNode;
            }
        }
        String name = null;
        int size = maxLineNode.getPath().size();
        if (size < 2) {
            name = maxLineNode.getRelativePath() + maxLineNode.getNodeName();
        } else {
            name = maxLineNode.getPath().get(size - 2) + "\\" + maxLineNode.getPath().get(size - 1) + "\\" + maxLineNode.getNodeName();
        }

        moduleNode.setNodeName(name);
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

    private ModuleNode createModuleByFileList(List<FileNode> fileNodeList) {
        ModuleNode moduleNode = new ModuleNode();
        moduleNode.setIncludedFiles(fileNodeList);
        moduleNode.setPath(fileNodeList.get(0).getPath());
        String relativePath = fileNodeList.get(0).getRelativePath();
        moduleNode.setNodeName(relativePath);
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
            ModuleNode newModuleNode = createModuleByFileList(subgraph);
            newModuleNode.setFullPath(subgraph.get(0).getAbsolutePath());
            newModuleNode.setNodeName(name + num);
            num++;
            moduleGraph.getNodes().add(newModuleNode);
        }
    }


    private List<List<FileNode>> getConnectedNodes(List<FileNode> includedFiles) {
        Set<FileNode> visited = new HashSet<FileNode>();
        List<List<FileNode>> components = new LinkedList<List<FileNode>>();
        List<FileNode> singleNodes = new LinkedList<FileNode>();
        for (FileNode node : includedFiles) {
            if (!visited.contains(node)) {
                List<FileNode> component = new LinkedList<FileNode>();
                dfs(node, visited, component, includedFiles);
                if (!component.isEmpty() && component.size() >= 2) {
                    components.add(component);
                } else if (!component.isEmpty()) {
                    singleNodes.add(component.get(0));
                }
            }
        }
        if (!singleNodes.isEmpty()) {
            components.add(singleNodes);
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


}

