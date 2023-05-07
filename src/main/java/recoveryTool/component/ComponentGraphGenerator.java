package recoveryTool.component;

import guru.nidi.graphviz.engine.Format;
import guru.nidi.graphviz.engine.Graphviz;
import guru.nidi.graphviz.model.MutableGraph;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.math3.linear.EigenDecomposition;
import org.apache.commons.math3.linear.MatrixUtils;
import org.apache.commons.math3.linear.RealMatrix;
import org.apache.commons.math3.linear.RealVector;
import org.apache.commons.math3.ml.clustering.*;
import org.apache.commons.math3.ml.distance.EuclideanDistance;
import org.apache.commons.math3.util.Pair;
import recoveryTool.component.graph.ComponentEdge;
import recoveryTool.component.graph.ComponentGraph;
import recoveryTool.component.graph.ComponentNode;
import recoveryTool.extractor.graph.DependencyType;
import recoveryTool.extractor.graph.FileEdge;
import recoveryTool.extractor.graph.FileNode;
import recoveryTool.module.graph.ModuleEdge;
import recoveryTool.module.graph.ModuleGraph;
import recoveryTool.module.graph.ModuleNode;
import guru.nidi.graphviz.parse.Parser;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.List;


public class ComponentGraphGenerator {
    private ComponentGraphGenerator() {
    }

    private static ComponentGraphGenerator componentGraphGenerator = null;

    //静态工厂方法
    public static ComponentGraphGenerator getInstance() {
        if (componentGraphGenerator == null) {
            componentGraphGenerator = new ComponentGraphGenerator();
        }
        return componentGraphGenerator;
    }


    private ModuleGraph moduleGraph;
    private ComponentGraph componentGraph;

    public List<ComponentGraph> generateComponentGraph(ModuleGraph moduleGraph) {
        componentGraph = new ComponentGraph();
        this.moduleGraph = moduleGraph;
        componentGraph.setSystemName(moduleGraph.getSystemName());
        componentGraph.setFileType(moduleGraph.getFileType());
        componentGraph.setKForClustering(moduleGraph.getKForClustering());
        componentGraph.setResultFolder(moduleGraph.getResultFolder());
        moduleGraph.sortNode();
        for (ModuleNode moduleNode : moduleGraph.getNodes()) {
            List<ModuleNode> list = new ArrayList<ModuleNode>();
            list.add(moduleNode);
            ComponentNode componentNode = mergeModuleNode(list);
            componentGraph.getNodes().add(componentNode);
        }
        for (ComponentNode node : componentGraph.getNodes()) {
            getComponentEdge(node);
        }

        preprocess();

        File componentGraphDot = null;
        try {
            componentGraphDot = componentGraph.generateDot("moduleAfterPreprocess.dot");
            MutableGraph componentG = new Parser().read(componentGraphDot);
            Graphviz.fromGraph(componentG).render(Format.SVG).toFile(new File(componentGraph.getResultFolder() + "\\moduleAfterPreprocess.svg"));
        } catch (IOException e) {
            e.printStackTrace();
        }

        Map<Integer, List<ComponentNode>> clusters = new HashMap<>();
        ComponentGraph componentGraphForHierarchicalCluster = new ComponentGraph(this.componentGraph);
        int[] labels = spectralCluster();

        for (int i = 0; labels != null && i < labels.length; i++) {
            if (!clusters.containsKey(labels[i])) {
                clusters.put(labels[i], new ArrayList<ComponentNode>());
            }
            clusters.get(labels[i]).add(componentGraph.getNodes().get(i));
        }
        for (List<ComponentNode> list : clusters.values()) {
            ComponentNode mergedComponentNode = list.get(0);
            for (int i = 1; i < list.size(); i++) {
                ComponentNode componentNode = list.get(i);
                mergedComponentNode = componentGraph.mergeNodes(mergedComponentNode, componentNode);
            }
        }
        componentGraph.mergeEdges();

        for (ComponentNode componentNode : componentGraph.getNodes()) {
            setDefaultName(componentNode);
        }
        Set<String> nameSet = new HashSet<String>();
        for (ComponentNode componentNode : componentGraph.getNodes()) {
            String name = renameNode(componentNode, nameSet);
            nameSet.add(name);
        }


        try {
            componentGraphDot = componentGraph.generateDot("componentBySpectralCluster.dot");
            MutableGraph componentG = new Parser().read(componentGraphDot);
            Graphviz.fromGraph(componentG).render(Format.SVG).toFile(new File(componentGraph.getResultFolder() +"\\componentBySpectralCluster.svg"));

            componentGraph.generateXML(componentGraph.getSystemName(), componentGraph.getSystemName() + "BySpectralCluster.xml");
            componentGraph.generateRSF("componentBySpectralCluster.rsf");
        } catch (IOException e) {
            e.printStackTrace();
        }
        justTestFile();
        justTestModule();

        hierarchicalCluster(componentGraphForHierarchicalCluster);
        System.out.println("hierarchical clustering divide your project into " + componentGraphForHierarchicalCluster.getNodes().size() + " components");
        try {
            componentGraphDot = componentGraphForHierarchicalCluster.generateDot("componentByHierarchicalCluster.dot");
            MutableGraph componentG = new Parser().read(componentGraphDot);
            Graphviz.fromGraph(componentG).render(Format.SVG).toFile(new File(componentGraph.getResultFolder() +"\\componentByHierarchicalCluster.svg"));

            componentGraphForHierarchicalCluster.generateXML(componentGraphForHierarchicalCluster.getSystemName(), componentGraphForHierarchicalCluster.getSystemName() + "ByHierarchicalCluster.xml");
            componentGraphForHierarchicalCluster.generateRSF("componentByHierarchicalCluster.rsf");
        } catch (IOException e) {
            e.printStackTrace();
        }
        List<ComponentGraph> returnList = new ArrayList<>();
        returnList.add(this.componentGraph);
        returnList.add(componentGraphForHierarchicalCluster);
        return returnList;
    }

    private void justTestFile() {
        for (ComponentNode componentNode : componentGraph.getNodes()) {
            Set<String> realDependencyFileName = new HashSet<>();
            Set<String> dependencyFileName = new HashSet<>();
            for (FileNode fileNode : componentNode.getIncludedFiles()) {
                dependencyFileName.add(fileNode.getNodeName());
                for (FileEdge toEdge : fileNode.getOutFileEdges()) {
                    realDependencyFileName.add(toEdge.getToFileNode().getNodeName());
                }
                for (FileEdge fromEdge : fileNode.getInFileEdges()) {
                    realDependencyFileName.add(fromEdge.getFromFileNode().getNodeName());
                }
            }
            for (ComponentEdge toEdge : componentNode.getOutComponentEdges()) {
                ComponentNode toNode = toEdge.getToComponentNode();
                for (FileNode containerNode : toNode.getIncludedFiles()) {
                    dependencyFileName.add(containerNode.getNodeName());
                }
            }
            for (ComponentEdge fromEdge : componentNode.getInComponentEdges()) {
                ComponentNode fromNode = fromEdge.getFromComponentNode();
                for (FileNode containerNode : fromNode.getIncludedFiles()) {
                    dependencyFileName.add(containerNode.getNodeName());
                }
            }
            for (String name : realDependencyFileName) {
                if (!dependencyFileName.contains(name)) {
                    System.out.println("file:");
                    System.out.println(componentNode.getNodeName() + " needs " + name);
                }
            }
        }
    }

    private void justTestModule() {
        for (ComponentNode componentNode : componentGraph.getNodes()) {
            Set<String> realDependencyModuleName = new HashSet<>();
            Set<String> dependencyModuleName = new HashSet<>();
            for (ModuleNode moduleNode : componentNode.getIncludedModules()) {
                dependencyModuleName.add(moduleNode.getNodeName());
                for (ModuleEdge toEdge : moduleNode.getOutModuleEdges()) {
                    realDependencyModuleName.add(toEdge.getToModuleNode().getNodeName());
                }
                for (ModuleEdge fromEdge : moduleNode.getInModuleEdges()) {
                    realDependencyModuleName.add(fromEdge.getFromModuleNode().getNodeName());
                }
            }
            for (ComponentEdge toEdge : componentNode.getOutComponentEdges()) {
                ComponentNode toNode = toEdge.getToComponentNode();
                for (ModuleNode containerNode : toNode.getIncludedModules()) {
                    dependencyModuleName.add(containerNode.getNodeName());
                }
            }
            for (ComponentEdge fromEdge : componentNode.getInComponentEdges()) {
                ComponentNode fromNode = fromEdge.getFromComponentNode();
                for (ModuleNode containerNode : fromNode.getIncludedModules()) {
                    dependencyModuleName.add(containerNode.getNodeName());
                }
            }
            for (String name : realDependencyModuleName) {
                if (!dependencyModuleName.contains(name)) {
                    System.out.println("module:");
                    System.out.println(componentNode.getNodeName() + " needs " + name);
                }
            }
        }
    }

    private void preprocess() {
        List<ComponentNode> domainList = null;
        domainList = componentGraph.getDomainNodes();
        mergeSingle(domainList);
        domainList = componentGraph.getDomainNodes();
//        mergeCouplesNode(domainList);
        domainList = componentGraph.getDomainNodes();
        mergeCloseCircle(domainList);
        mergeOpenCircle(domainList);
        mergeTransitiveCircle(domainList);
    }

    public String renameNode(ComponentNode node, Set<String> nameSet) {
        Map<String, Integer> dirMap = new HashMap<>();
        List<FileNode> files = node.getIncludedFiles();
        Set<FileNode> visited = new HashSet<>();
        double totValidLine = (double) node.getValidLine();
        for (int i = 0; i < files.size(); i++) {
            FileNode fileNode1 = files.get(i);
            if (!visited.contains(fileNode1)) {
                visited.add(fileNode1);
                String dir = fileNode1.getRelativePath();
                int validLine = fileNode1.getValidLine();
                if (dirMap.containsKey(dir)) {
                    validLine += dirMap.get(dir);
                }
                for (int j = i + 1; j < files.size(); j++) {
                    if (isSameDir(fileNode1, files.get(j))) {
                        visited.add(files.get(j));
                        validLine += files.get(j).getValidLine();
                    }
                }
                dirMap.put(dir, validLine);
            }
        }

        List<Map.Entry<String, Integer>> dirList = new ArrayList<>(dirMap.entrySet());
        dirList.sort((a, b) -> b.getValue() - a.getValue());
        if (dirList.size() == 1 || (((double) dirList.get(0).getValue()) / totValidLine) > 0.7) {
            if (!nameSet.contains(dirList.get(0).getKey())) {
                node.setNodeName(dirList.get(0).getKey());
                return dirList.get(0).getKey();
            }
        } else {
            Map<String, Integer> fatherDirMap = new HashMap<>();
            for (Map.Entry<String, Integer> entry : dirList) {
                String dir = entry.getKey();
                if (fatherDirMap.containsKey(dir)) {
                    int tmp = fatherDirMap.get(dir);
                    fatherDirMap.put(dir, tmp + dirMap.get(dir));
                } else if (isAncestor(dir, dirMap)) {
                    fatherDirMap.put(dir, dirMap.get(dir));
                } else {
                    String fatherDir = getFather(dir);
                    if (fatherDir != null) {
                        if (fatherDirMap.containsKey(fatherDir)) {
                            int tmp = fatherDirMap.get(fatherDir);
                            fatherDirMap.put(fatherDir, tmp + dirMap.get(dir));
                        } else {
                            fatherDirMap.put(fatherDir, dirMap.get(dir));
                        }
                    } else {
                        fatherDirMap.put(dir, dirMap.get(dir));
                    }
                }
            }
            List<Map.Entry<String, Integer>> fatherDirList = new ArrayList<>(fatherDirMap.entrySet());
            fatherDirList.sort((a, b) -> b.getValue() - a.getValue());
            if (fatherDirList.size() == 1 || (((double) fatherDirList.get(0).getValue()) / totValidLine) > 0.7) {
                if (!nameSet.contains(fatherDirList.get(0).getKey())) {
                    node.setNodeName(fatherDirList.get(0).getKey());
                    return fatherDirList.get(0).getKey();
                } else if (!nameSet.contains(dirList.get(0).getKey())) {
                    node.setNodeName(dirList.get(0).getKey());
                    return dirList.get(0).getKey();
                }
            }
        }
        return node.getNodeName();
    }

    private boolean isAncestor(String dir, Map<String, Integer> dirMap) {
        for (String otherDir : dirMap.keySet()) {
            if (dir.equals(otherDir)) {
                continue;
            }
            if (otherDir.contains(dir)) {
                return true;
            }
        }
        return false;
    }

    private boolean isSameDir(FileNode file1, FileNode file2) {
        return file1.getParentPath().equals(file2.getParentPath());
    }

    private String getFather(String dir) {
        // 实现查找多个目录的共同父目录的逻辑
        int end = dir.lastIndexOf("\\");
        if (end == -1) {
            return null;
        }
        return dir.substring(0, end);
    }

    private void setDefaultName(ComponentNode componentNode) {
        ModuleNode maxLineNode = componentNode.getIncludedModules().get(0);
        for (int i = 1; i < componentNode.getIncludedModules().size(); i++) {
            ModuleNode moduleNode = componentNode.getIncludedModules().get(i);
            if (moduleNode.getValidLine() > maxLineNode.getValidLine()) {
                maxLineNode = moduleNode;
            }
        }
        componentNode.setNodeName(maxLineNode.getNodeName());
    }

    public void mergeSingle(List<ComponentNode> domainNodes) {

        List<ComponentNode> nodes = new ArrayList<ComponentNode>(domainNodes);
        for (ComponentNode domainNode : nodes) {
            List<ComponentEdge> inEdges = new ArrayList<ComponentEdge>(domainNode.getInComponentEdges());
            for (ComponentEdge inEdge : inEdges) {
                ComponentNode fromNode = inEdge.getFromComponentNode();
                if (!domainNodes.contains(fromNode) && fromNode.getInComponentEdges().isEmpty() && fromNode.getOutComponentEdges().size() == 1) {
                    domainNode = componentGraph.mergeNodes(domainNode, fromNode);
                }
            }

            List<ComponentEdge> outEdges = new ArrayList<ComponentEdge>(domainNode.getOutComponentEdges());
            for (ComponentEdge outEdge : outEdges) {
                ComponentNode toNode = outEdge.getToComponentNode();
                if (!domainNodes.contains(toNode) && toNode.getOutComponentEdges().isEmpty() && toNode.getInComponentEdges().size() == 1) {
                    domainNode = componentGraph.mergeNodes(domainNode, toNode);
                }
            }
        }
        componentGraph.mergeEdges();
    }

    public void mergeCouplesNode(List<ComponentNode> domainNodes) {
        // 遍历图中的所有边，找到所有存在双向依赖的边
        boolean hasCouples;
        List<ComponentEdge> edges = new ArrayList<>(componentGraph.getEdges());
        do {
            hasCouples = false;
            for (ComponentEdge edge : edges) {
                if (componentGraph.getEdges().contains(edge)) {
                    ComponentNode pre = edge.getFromComponentNode();
                    ComponentNode post = edge.getToComponentNode();
                    // 检查是否存在反向依赖边，即双向依赖
                    if (componentGraph.existEdge(post, pre)) {
                        // 合并两个节点
                        if (domainNodes.contains(pre)) {
                            componentGraph.mergeNodes(pre, post);
                        } else if (domainNodes.contains(post)) {
                            componentGraph.mergeNodes(post, pre);
                        } else {
                            componentGraph.mergeNodes(pre, post);
                        }

                        hasCouples = true;
                    }
                }
            }
        } while (hasCouples);
        componentGraph.mergeEdges();
    }

    public void mergeCloseCircle(List<ComponentNode> domainNodes) {
        // 使用深度优先搜索算法寻找图中的环结构
        List<ComponentNode> circleNodes;
        while ((circleNodes = componentGraph.findCloseCircleNodes(domainNodes)) != null) {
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
                ComponentNode firstNodeInCircle = circleNodes.get(firstId);
                // 将环中其余节点都合并至第一个节点中
                for (i = 0; i < circleNodes.size(); i++) {
                    if (i != firstId) {
                        firstNodeInCircle = componentGraph.mergeNodes(firstNodeInCircle, circleNodes.get(i));
                    }
                }
            }
            domainNodes = componentGraph.getDomainNodes();
        }
        componentGraph.mergeEdges();

    }

    public void mergeOpenCircle(List<ComponentNode> domainNodes) {
        // 使用深度优先搜索算法寻找图中的环结构
        List<ComponentNode> circleNodes;
        while ((circleNodes = componentGraph.findOpenCircleNodes(domainNodes)) != null) {
            boolean containDomain = false;
            int i = 0;
            for (i = 0; i < circleNodes.size(); i++) {
                if (domainNodes.contains(circleNodes.get(i))) {
                    containDomain = true;
                    break;
                }
            }
            if (containDomain) {
//                // 定位环中的第一个节点
//                int firstId = i;
//                ComponentNode firstNodeInCircle = circleNodes.get(firstId);
//                // 将环中其余节点都合并至第一个节点中
//                for (i = 0; i < circleNodes.size(); i++) {
//                    if (i != firstId) {
//                        firstNodeInCircle = componentGraph.mergeNodes(firstNodeInCircle, circleNodes.get(i));
//                    }
//                }
            } else {
                ComponentNode firstNodeInCircle = circleNodes.get(0);
                // 将环中其余节点都合并至第一个节点中
                for (i = 1; i < circleNodes.size(); i++) {
                    firstNodeInCircle = componentGraph.mergeNodes(firstNodeInCircle, circleNodes.get(i));
                }
            }
            domainNodes = componentGraph.getDomainNodes();
        }
        componentGraph.mergeEdges();

    }

    public void mergeTransitiveCircle(List<ComponentNode> domainNodes) {
        // 使用深度优先搜索算法寻找图中的环结构
        List<ComponentNode> circleNodes;
        while ((circleNodes = componentGraph.findTransitiveCircle(domainNodes)) != null) {
            boolean containDomain = false;
            int i = 0;
            for (i = 0; i < circleNodes.size(); i++) {
                if (domainNodes.contains(circleNodes.get(i))) {
                    containDomain = true;
                    break;
                }
            }
            if (containDomain) {
//                // 定位环中的第一个节点
//                int firstId = i;
//                ComponentNode firstNodeInCircle = circleNodes.get(firstId);
//                // 将环中其余节点都合并至第一个节点中
//                for (i = 0; i < circleNodes.size(); i++) {
//                    if (i != firstId) {
//                        firstNodeInCircle = componentGraph.mergeNodes(firstNodeInCircle, circleNodes.get(i));
//                    }
//                }
            } else {
                ComponentNode firstNodeInCircle = circleNodes.get(0);
                // 将环中其余节点都合并至第一个节点中
                for (i = 1; i < circleNodes.size(); i++) {
                    firstNodeInCircle = componentGraph.mergeNodes(firstNodeInCircle, circleNodes.get(i));
                }
            }
            domainNodes = componentGraph.getDomainNodes();
        }
        componentGraph.mergeEdges();
    }

    private ComponentNode mergeModuleNode(List<ModuleNode> moduleNodeList) {
        ComponentNode componentNode = new ComponentNode();
        componentNode.setIncludedModules(moduleNodeList);
        componentNode.setPath(getCommonPath(moduleNodeList));
        componentNode.setNodeName(moduleNodeList.get(0).getNodeName());
        for (ModuleNode moduleNode : moduleNodeList) {
            int lines = moduleNode.getValidLine() + componentNode.getValidLine();
            componentNode.setValidLine(lines);
        }
        return componentNode;
    }

    private void getComponentEdge(ComponentNode componentNode) {
        List<ModuleNode> moduleNodeList = componentNode.getIncludedModules();
        Map<ComponentNode, List<ModuleEdge>> fromMap = new HashMap<ComponentNode, List<ModuleEdge>>();//<A，List>List代表A节点指向该模块文件节点的所有入边

        for (ModuleNode moduleNode : moduleNodeList) {
            //对于集合中所有顶点的入边，如果他们都来同一个节点A，则将这些边的集合List放进fromMap，记作<A,List>
            for (ModuleEdge moduleEdge : moduleNode.getInModuleEdges()) {
                ModuleNode fromModuleNode = moduleEdge.getFromModuleNode();
                ComponentNode fromComponentNode = componentGraph.getComponentNodeByModuleNode(fromModuleNode);
                if (fromMap.containsKey(fromComponentNode)) {
                    fromMap.get(fromComponentNode).add(moduleEdge);
                } else {
                    List<ModuleEdge> list = new LinkedList<ModuleEdge>();
                    list.add(moduleEdge);
                    fromMap.put(fromComponentNode, list);
                }
            }
        }

        //将来自同一节点或者指向同一节点的边融合为新的边(componentEdge)
        ComponentNode toNode = componentNode;
        for (ComponentNode fromNode : fromMap.keySet()) {
            if (toNode == fromNode) {
                continue;
            }
            ComponentEdge componentEdge = mergeModuleEdge(fromMap.get(fromNode));
            componentEdge.setFromComponentNode(fromNode);
            componentEdge.setToComponentNode(toNode);

            toNode.getInComponentEdges().add(componentEdge);
            fromNode.getOutComponentEdges().add(componentEdge);
            componentGraph.getEdges().add(componentEdge);
        }
    }

    private ComponentEdge mergeModuleEdge(List<ModuleEdge> moduleEdgeList) {
        ComponentEdge componentEdge = new ComponentEdge();
        Map<DependencyType, Integer> typeComponent = componentEdge.getType();
        //遍历每个文件边的依赖关系
        for (ModuleEdge moduleEdge : moduleEdgeList) {
            Map<DependencyType, Integer> typeModule = moduleEdge.getType();
            for (DependencyType dependency : typeModule.keySet()) {
                //如果存在依赖则累加次数，不存在则加入新依赖
                if (typeComponent.containsKey(dependency)) {
                    int value = typeComponent.get(dependency);
                    value += typeModule.get(dependency);
                    typeComponent.put(dependency, value);
                } else {
                    typeComponent.put(dependency, typeModule.get(dependency));
                }
            }
        }
        return componentEdge;
    }

    private List<String> getCommonPath(List<ModuleNode> moduleNodeList) {
        List<String> commonPath = moduleNodeList.get(0).getPath();
        int i = 0;
        for (i = 1; i < moduleNodeList.size(); i++) {
            List<String> path = moduleNodeList.get(i).getPath();
            int j = 0;
            for (j = 0; j < path.size() && j < commonPath.size(); j++) {
                if (!path.get(j).equals(commonPath.get(j))) {
                    break;
                }
            }
            commonPath = commonPath.subList(0, j);
        }
        return commonPath;
    }

    // 根据边的权值构建图的邻接矩阵
    public double[][] buildGraphMatrix(ComponentGraph componentGraph, int n, List<ComponentNode> nodeList) {
        double[][] graphMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                graphMatrix[i][j] = 0;
            }
        }
        for (ComponentEdge edge : componentGraph.getEdges()) {
            int row = nodeList.indexOf(edge.getFromComponentNode());
            int col = nodeList.indexOf(edge.getToComponentNode());
            if (row >= 0 && row < n && col >= 0 && col < n) {
                graphMatrix[row][col] += edge.getWeight();
            }
        }
        return graphMatrix;
    }


    // 根据边的权值构建图的相似度矩阵
    public double[][] buildSimilarityMatrix(int n, List<ComponentNode> nodeList) {

        double[][] similarityMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                similarityMatrix[i][j] = 0;
            }
        }
        for (ComponentEdge edge : componentGraph.getEdges()) {
            int row = nodeList.indexOf(edge.getFromComponentNode());
            int col = nodeList.indexOf(edge.getToComponentNode());
            if (row >= 0 && row < n && col >= 0 && col < n) {
                similarityMatrix[row][col] += edge.getWeight();
                similarityMatrix[col][row] += edge.getWeight();
            }
        }
        return similarityMatrix;
    }

    public double[][] buildDegreeMatrix(double[][] similarityMatrix) {
        int n = similarityMatrix.length;
        double[][] degreeMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            double sum = 0.0;
            for (int j = 0; j < n; j++) {
                degreeMatrix[i][j] = 0;
                sum += similarityMatrix[i][j];
            }
            degreeMatrix[i][i] = sum;
        }
        return degreeMatrix;
    }


    // 构建拉普拉斯矩阵
    public double[][] buildLaplacianMatrix(double[][] degreeMatrix, double[][] similarityMatrix) {
        int n = similarityMatrix.length;
        double[][] laplacianMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                laplacianMatrix[i][j] = degreeMatrix[i][j] - similarityMatrix[i][j];
            }
        }
        return laplacianMatrix;
    }

    public double[][] buildNormalizedLaplacianMatrix(double[][] laplacianMatrix, double[][] degreeMatrix) {
        int n = laplacianMatrix.length;
        double[][] normalizedLaplacianMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                normalizedLaplacianMatrix[i][j] = laplacianMatrix[i][j] / Math.sqrt(degreeMatrix[i][i] * degreeMatrix[j][j]);
            }
        }
        return normalizedLaplacianMatrix;
    }

    // 对拉普拉斯矩阵进行特征值分解，并将前k个特征向量作为新的数据点
    public double[][] transformData(double[][] laplacianMatrix, int k) {
        int n = laplacianMatrix.length;
        double[][] data = new double[k][n];
        RealMatrix laplacian = MatrixUtils.createRealMatrix(laplacianMatrix);
        EigenDecomposition eigen = new EigenDecomposition(laplacian);
        RealMatrix eigenvectors = eigen.getV();
        for (int i = 0; i < k; i++) {
            RealVector eigenvector = eigenvectors.getColumnVector(n - i - 1);
            double[] component = eigenvector.toArray();
            for (int j = 0; j < n; j++) {
                data[i][j] = component[j];
            }
        }

        return data;
    }

    // 使用KMeans算法对新的数据点进行聚类
    public int[] KMeansCluster(double[][] data, int k) {
        int n = data[0].length;
        KMeansPlusPlusClusterer<DoublePoint> kmeans = new KMeansPlusPlusClusterer<>(k, 1000);
        List<CentroidCluster<DoublePoint>> clusters = kmeans.cluster(toPointList(data));
        int[] labels = new int[n];
        for (int i = 0; i < clusters.size(); i++) {
            Cluster<DoublePoint> cluster = clusters.get(i);
            List<DoublePoint> points = cluster.getPoints();
            for (int j = 0; j < points.size(); j++) {
                DoublePoint point = points.get(j);
                int index = ArrayUtils.indexOf(data, point.getPoint());
                labels[index] = i;
            }
        }
        return labels;
    }

    public double[][] transpose(double[][] matrix) {
        int rows = matrix.length;
        int cols = matrix[0].length;
        double[][] transpose = new double[cols][rows];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                transpose[j][i] = matrix[i][j];
            }
        }
        return transpose;
    }


    public int[] KMeansCluster(double[][] data1, int maxIterations, int[] centerId) {
        int k = centerId.length;
        double[][] data = transpose(data1);
        int n = data.length;
        double[][] centroids = new double[k][data[0].length];
        EuclideanDistance euclideanDistance = new EuclideanDistance();

        // 选择k个初始聚类中心
        Random random = new Random();
        for (int i = 0; i < k; i++) {
            centroids[i] = data[centerId[i]].clone();
        }

        int[] labels = new int[n];
        for (int i = 0; i < n; i++) {
            labels[i] = -1;
        }
        boolean converged = false;
        int iteration = 0;

        // 开始迭代直到聚类中心不再变化或者达到最大迭代次数
        while (!converged && iteration < maxIterations) {
            converged = true;

            // 更新每个样本的聚类标签
            for (int i = 0; i < n; i++) {
                double minDistance = Double.MAX_VALUE;
                int label = -1;
                for (int j = 0; j < k; j++) {
                    double distance = euclideanDistance.compute(data[i], centroids[j]);
                    if (distance < minDistance) {
                        minDistance = distance;
                        label = j;
                    }
                }
                if (labels[i] != label) {
                    converged = false;
                    labels[i] = label;
                }
            }

            // 更新每个聚类的中心
            for (int i = 0; i < k; i++) {
                double[] newCentroid = new double[data[0].length];
                int numPoints = 0;
                for (int j = 0; j < n; j++) {
                    if (labels[j] == i) {
                        for (int l = 0; l < data[0].length; l++) {
                            newCentroid[l] += data[j][l];
                        }
                        numPoints++;
                    }
                }
                if (numPoints > 0) {
                    for (int l = 0; l < data[0].length; l++) {
                        newCentroid[l] /= numPoints;
                    }
                    if (!Arrays.equals(centroids[i], newCentroid)) {
                        converged = false;
                        centroids[i] = newCentroid.clone();
                    }
                }
            }
            iteration++;
        }
        return labels;
    }


    private List<DoublePoint> toPointList(double[][] points) {
        List<DoublePoint> vectors = new ArrayList<>();
        for (double[] point : points) {
            DoublePoint newPoint = new DoublePoint(point);
            vectors.add(newPoint);
        }
        return vectors;
    }

    private int[] chooseKNodeByDegree(ComponentGraph componentGraph, List<ComponentNode> aloneNode) {
        int tot = componentGraph.getNodes().size() - aloneNode.size();
        tot = (int) Math.ceil((double) tot / 5);
        int[] ans = new int[tot];
        int cnt = 0;
        for (int i = 0; i < componentGraph.getNodes().size() && cnt < tot; i++) {
            ComponentNode node = componentGraph.getNodes().get(i);
            if (!aloneNode.contains(node)) {
                ans[cnt++] = i;
            }
        }

        return ans;
    }

    private int[] chooseKNodeByK(List<ComponentNode> aloneNode, int k) {
        int tot = componentGraph.getNodes().size() - aloneNode.size();
        if (tot < k) {
            k = tot;
        }
        System.out.println("spectral clustering divide your project into " + k + " components");
        int[] ans = new int[k];
        int cnt = 0;
        for (int i = 0; i < componentGraph.getNodes().size() && cnt < k; i++) {
            ComponentNode node = componentGraph.getNodes().get(i);
            if (!aloneNode.contains(node)) {
                ans[cnt++] = i;
            }
        }

        return ans;
    }

    private int[] spectralCluster() {

        componentGraph.sortNodeForPreprocess();
        List<ComponentNode> aloneNode = componentGraph.getAloneNode();
        // 构建图的节点、边和边权重信息
        List<ComponentNode> nodes = componentGraph.getNodes();
        //非孤立的点个数
        int n = componentGraph.getNodes().size() - aloneNode.size();
        if (n <= 3) {
            System.out.println("the number of points is too small");
            return null;
        }

        // 根据边的权值构建图的相似度矩阵
        double[][] similarityMatrix = buildSimilarityMatrix(n, nodes);

        double[][] degreeMatrix = buildDegreeMatrix(similarityMatrix);

        // 构建拉普拉斯矩阵
        double[][] laplacianMatrix = buildLaplacianMatrix(degreeMatrix, similarityMatrix);

        // 标准化拉普拉斯矩阵
        double[][] normalizedLaplacianMatrix = buildNormalizedLaplacianMatrix(laplacianMatrix, degreeMatrix);

        // 对拉普拉斯矩阵进行特征值分解，并将前k个特征向量作为新的数据点
        int[] centerNodesId = chooseKNodeByK(aloneNode, componentGraph.getKForClustering());
        int k = centerNodesId.length;
        double[][] data = transformData(normalizedLaplacianMatrix, k);

        // 使用KMeans算法对新的数据点进行聚类
        return KMeansCluster(data, 1000, centerNodesId);
    }

    private void hierarchicalCluster(ComponentGraph componentGraph) {
        int finalNodesNum = componentGraph.getKForClustering();

        while (componentGraph.getNodes().size() > finalNodesNum) {
            componentGraph.sortNodeForPreprocess();
            List<ComponentNode> aloneNode = componentGraph.getAloneNode();
            // 构建图的节点、边和边权重信息
            List<ComponentNode> nodes = componentGraph.getNodes();
            //非孤立的点个数
            int n = componentGraph.getNodes().size() - aloneNode.size();
            if (n <= 3) {
                System.out.println("the number of points is too small");
                return;
            }
            int[] centerNodesId = chooseKNodeByDegree(componentGraph, aloneNode);
            int k = centerNodesId.length;

            // 根据边的权值构建图的邻接矩阵
            double[][] graphMatrix = buildGraphMatrix(componentGraph, n, nodes);
            double maxSim = 0;
            int targetId = -1, centerId = -1;
            for (int i = 0; i < k; i++) {
                int id = centerNodesId[i];
                for (int j = 0; j < n; j++) {
                    if (graphMatrix[id][j] > maxSim || graphMatrix[j][id] > maxSim) {
                        ComponentNode centerNode = componentGraph.getNodes().get(id);
                        ComponentNode targetNode = componentGraph.getNodes().get(j);
                        if (centerNode.getValidLine() + targetNode.getValidLine() < 0.2 * componentGraph.getTotalLines()) {
                            maxSim = graphMatrix[id][j];
                            targetId = j;
                            centerId = id;
                        }
                    }
                }
            }
            if (targetId != -1 && centerId != -1) {
                ComponentNode centerNode = componentGraph.getNodes().get(centerId);
                ComponentNode targetNode = componentGraph.getNodes().get(targetId);
                componentGraph.mergeNodes(centerNode, targetNode);
                componentGraph.mergeEdges();
            } else {
                return;
            }
        }
    }


//    public static void main(String[] args) {
//        //测试数据生成
//        createComponentNodes();
//        List<ComponentNode> nodes = componentGraph.getNodes();
//        int[] labels = getInstance().spectralCluster();
//
//        // 输出聚类结果
//        for (int i = 0; i < nodes.size(); i++) {
//            if (i < labels.length) {
//                ComponentNode node = nodes.get(i);
//                System.out.println(node.getNodeName() + " belongs to cluster " + labels[i]);
//            } else {
//                ComponentNode node = nodes.get(i);
//                System.out.println(node.getNodeName() + " is alone");
//            }
//        }
//    }


    public List<ComponentNode> createComponentNodes() {
        List<ComponentNode> ans = new ArrayList<ComponentNode>();
        List<ComponentEdge> ansE = new ArrayList<ComponentEdge>();

        // 创建顶点
        ComponentNode node1 = new ComponentNode("node1");
        ComponentNode node2 = new ComponentNode("node2");
        ComponentNode node3 = new ComponentNode("node3");
        ComponentNode node4 = new ComponentNode("node4");
        ComponentNode node5 = new ComponentNode("node5");
        ComponentNode node6 = new ComponentNode("node6");
//        ComponentNode node7 = new ComponentNode("node7");
//        ComponentNode node8 = new ComponentNode("node8");
//        ComponentNode node9 = new ComponentNode("node9");
        ans.add(node1);
        ans.add(node2);
        ans.add(node3);
        ans.add(node4);
        ans.add(node5);
        ans.add(node6);
//        ans.add(node7);
//        ans.add(node8);
//        ans.add(node9);


// 创建边
        ComponentEdge edge1 = new ComponentEdge(1.0, node1, node2);
        ComponentEdge edge2 = new ComponentEdge(1.0, node2, node3);
        ComponentEdge edge3 = new ComponentEdge(1.0, node3, node1);
        ComponentEdge edge4 = new ComponentEdge(1.0, node1, node4);
        ComponentEdge edge5 = new ComponentEdge(1.0, node4, node5);
        ComponentEdge edge6 = new ComponentEdge(1.0, node5, node6);
        ComponentEdge edge7 = new ComponentEdge(1.0, node6, node4);
//        ComponentEdge edge8 = new ComponentEdge(1.0, node4, node7);
//        ComponentEdge edge9 = new ComponentEdge(1.0, node7, node8);
//        ComponentEdge edge10 = new ComponentEdge(1.0, node8, node9);
//        ComponentEdge edge11 = new ComponentEdge(1.0, node9, node7);
//        ComponentEdge edge12 = new ComponentEdge(1.0, node7, node1);

        ansE.add(edge1);
        ansE.add(edge2);
        ansE.add(edge3);
        ansE.add(edge4);
        ansE.add(edge5);
        ansE.add(edge6);
        ansE.add(edge7);
//        ansE.add(edge8);
//        ansE.add(edge9);
//        ansE.add(edge10);
//        ansE.add(edge11);
//        ansE.add(edge12);


// 将边添加到顶点
        node1.addOutEdge(edge1);
        node2.addInEdge(edge1);

        node2.addOutEdge(edge2);
        node3.addInEdge(edge2);

        node3.addOutEdge(edge3);
        node1.addInEdge(edge3);

        node1.addOutEdge(edge4);
        node4.addInEdge(edge4);

        node4.addOutEdge(edge5);
        node5.addInEdge(edge5);

        node5.addOutEdge(edge6);
        node6.addInEdge(edge6);

        node6.addOutEdge(edge7);
        node4.addInEdge(edge7);

//        node4.addOutEdge(edge8);
//        node7.addInEdge(edge8);
//
//        node7.addOutEdge(edge9);
//        node8.addInEdge(edge9);
//
//        node8.addOutEdge(edge10);
//        node9.addInEdge(edge10);
//
//        node9.addOutEdge(edge11);
//        node7.addInEdge(edge11);
//
//        node7.addOutEdge(edge12);
//        node1.addInEdge(edge12);

        componentGraph.setNodes(ans);
        componentGraph.setEdges(ansE);
        return ans;
    }

}
