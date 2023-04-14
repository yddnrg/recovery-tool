package recoveryTool.componentization;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.math3.linear.EigenDecomposition;
import org.apache.commons.math3.linear.MatrixUtils;
import org.apache.commons.math3.linear.RealMatrix;
import org.apache.commons.math3.linear.RealVector;
import org.apache.commons.math3.ml.clustering.*;
import org.apache.commons.math3.ml.distance.EuclideanDistance;
import recoveryTool.componentization.graph.ComponentEdge;
import recoveryTool.componentization.graph.ComponentGraph;
import recoveryTool.componentization.graph.ComponentNode;
import recoveryTool.extractor.graph.DependencyType;
import recoveryTool.extractor.graph.FileGraph;
import recoveryTool.modularity.ModuleGraphGenerator;
import recoveryTool.modularity.graph.ModuleEdge;
import recoveryTool.modularity.graph.ModuleGraph;
import recoveryTool.modularity.graph.ModuleNode;

import java.util.*;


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

    private ModuleGraph moduleGraph = ModuleGraph.getInstance();
    private ComponentGraph componentGraph = ComponentGraph.getInstance();
    private ModuleGraphGenerator moduleGraphGenerator = ModuleGraphGenerator.getInstance();

    public void generateComponentGraph() {
        moduleGraph.sortNode();
        moduleGraphGenerator.preprocess();

        Map<Integer, List<ModuleNode>> clusters = new HashMap<>();
        int[] labels = spectralCluster();
        for (int i = 0; i < labels.length; i++) {
            if (!clusters.containsKey(labels[i])) {
                clusters.put(labels[i], new ArrayList<ModuleNode>());
            }
            clusters.get(labels[i]).add(moduleGraph.getNodes().get(i));
        }
        for (List<ModuleNode> list : clusters.values()) {
            ComponentNode componentNode = mergeModuleNode(list);
            componentGraph.getNodes().add(componentNode);
        }
        for (ComponentNode node : componentGraph.getNodes()) {
            getComponentEdge(node);
        }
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


    // 根据边的权值构建图的相似度矩阵
    public double[][] buildSimilarityMatrix(int n, List<ModuleNode> nodes) {
        List<ModuleNode> nodeList = moduleGraph.getNodes();
        double[][] similarityMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                similarityMatrix[i][j] = 0;
            }
        }
        for (ModuleEdge edge : moduleGraph.getEdges()) {
            int row = nodeList.indexOf(edge.getFromModuleNode());
            int col = nodeList.indexOf(edge.getToModuleNode());
            similarityMatrix[row][col] += edge.getWeight();
            similarityMatrix[col][row] += edge.getWeight();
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

        // 随机选择k个初始聚类中心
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

    private int[] chooseKNode(List<ModuleNode> aloneNode) {
        int tot = moduleGraph.getNodes().size() - aloneNode.size();
        tot = (int) Math.ceil((double) tot / 3);
        int[] ans = new int[tot];
        int cnt = 0;
        for (int i = 0; i < moduleGraph.getNodes().size(); i++) {
            ModuleNode node = moduleGraph.getNodes().get(i);
            if ((!aloneNode.contains(node)) && i < tot) {
                ans[cnt++] = i;
            }
        }

        return ans;
    }

    private int[] spectralCluster() {

        moduleGraph.sortNode();
        List<ModuleNode> aloneNode = moduleGraph.getAloneNode();
        // 构建图的节点、边和边权重信息
        List<ModuleNode> nodes = moduleGraph.getNodes();
        //非孤立的点个数
        int n = moduleGraph.getNodes().size() - aloneNode.size();

        // 根据边的权值构建图的相似度矩阵
        double[][] similarityMatrix = buildSimilarityMatrix(n, nodes);

        double[][] degreeMatrix = buildDegreeMatrix(similarityMatrix);

        // 构建拉普拉斯矩阵
        double[][] laplacianMatrix = buildLaplacianMatrix(degreeMatrix, similarityMatrix);

        // 标准化拉普拉斯矩阵
        double[][] normalizedLaplacianMatrix = buildNormalizedLaplacianMatrix(laplacianMatrix, degreeMatrix);

        // 对拉普拉斯矩阵进行特征值分解，并将前k个特征向量作为新的数据点
        int[] centerNodesId = chooseKNode(aloneNode);
        int k = centerNodesId.length;
        double[][] data = transformData(normalizedLaplacianMatrix, k);

        // 使用KMeans算法对新的数据点进行聚类
        return KMeansCluster(data, 1000, centerNodesId);
    }

//    public static void main(String[] args) {
//        //测试数据生成
//        createModuleNodes();
//        List<ModuleNode> nodes = moduleGraph.getNodes();
//        int[] labels = getInstance().spectralCluster();
//
//        // 输出聚类结果
//        for (int i = 0; i < nodes.size(); i++) {
//            if (i < labels.length) {
//                ModuleNode node = nodes.get(i);
//                System.out.println(node.getNodeName() + " belongs to cluster " + labels[i]);
//            } else {
//                ModuleNode node = nodes.get(i);
//                System.out.println(node.getNodeName() + " is alone");
//            }
//        }
//    }


    public List<ModuleNode> createModuleNodes() {
        List<ModuleNode> ans = new ArrayList<ModuleNode>();
        List<ModuleEdge> ansE = new ArrayList<ModuleEdge>();

        // 创建顶点
        ModuleNode node1 = new ModuleNode("node1");
        ModuleNode node2 = new ModuleNode("node2");
        ModuleNode node3 = new ModuleNode("node3");
        ModuleNode node4 = new ModuleNode("node4");
        ModuleNode node5 = new ModuleNode("node5");
        ModuleNode node6 = new ModuleNode("node6");
//        ModuleNode node7 = new ModuleNode("node7");
//        ModuleNode node8 = new ModuleNode("node8");
//        ModuleNode node9 = new ModuleNode("node9");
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
        ModuleEdge edge1 = new ModuleEdge(1.0, node1, node2);
        ModuleEdge edge2 = new ModuleEdge(1.0, node2, node3);
        ModuleEdge edge3 = new ModuleEdge(1.0, node3, node1);
        ModuleEdge edge4 = new ModuleEdge(1.0, node1, node4);
        ModuleEdge edge5 = new ModuleEdge(1.0, node4, node5);
        ModuleEdge edge6 = new ModuleEdge(1.0, node5, node6);
        ModuleEdge edge7 = new ModuleEdge(1.0, node6, node4);
//        ModuleEdge edge8 = new ModuleEdge(1.0, node4, node7);
//        ModuleEdge edge9 = new ModuleEdge(1.0, node7, node8);
//        ModuleEdge edge10 = new ModuleEdge(1.0, node8, node9);
//        ModuleEdge edge11 = new ModuleEdge(1.0, node9, node7);
//        ModuleEdge edge12 = new ModuleEdge(1.0, node7, node1);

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

        moduleGraph.setNodes(ans);
        moduleGraph.setEdges(ansE);
        return ans;
    }

}
