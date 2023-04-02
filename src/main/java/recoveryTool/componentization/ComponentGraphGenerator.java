package recoveryTool.componentization;

import guru.nidi.graphviz.engine.Format;
import guru.nidi.graphviz.engine.Graphviz;
import guru.nidi.graphviz.model.MutableGraph;
import guru.nidi.graphviz.parse.Parser;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.math3.linear.EigenDecomposition;
import org.apache.commons.math3.linear.MatrixUtils;
import org.apache.commons.math3.linear.RealMatrix;
import org.apache.commons.math3.linear.RealVector;
import org.apache.commons.math3.ml.clustering.*;
import org.apache.commons.math3.ml.distance.DistanceMeasure;
import org.apache.commons.math3.ml.distance.EuclideanDistance;
import recoveryTool.extractor.FileGraphGenerator;
import recoveryTool.extractor.graph.FileGraph;
import recoveryTool.modularity.ModuleGraphGenerator;
import recoveryTool.modularity.graph.ModuleEdge;
import recoveryTool.modularity.graph.ModuleGraph;
import recoveryTool.modularity.graph.ModuleNode;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;


public class ComponentGraphGenerator {

    private static ModuleGraph moduleGraph = ModuleGraph.getInstance();


    // 根据边的权值构建图的相似度矩阵
    public static double[][] buildSimilarityMatrix(int n, List<ModuleNode> nodes) {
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
            similarityMatrix[row][col] = edge.getWeight();
            similarityMatrix[col][row] = edge.getWeight();
        }
        return similarityMatrix;
    }

    public static double[][] buildDegreeMatrix(double[][] similarityMatrix) {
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
    public static double[][] buildLaplacianMatrix(double[][] degreeMatrix, double[][] similarityMatrix) {
        int n = similarityMatrix.length;
        double[][] laplacianMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                laplacianMatrix[i][j] = degreeMatrix[i][j] - similarityMatrix[i][j];
            }
        }
        return laplacianMatrix;
    }

    public static double[][] buildNormalizedLaplacianMatrix(double[][] laplacianMatrix, double[][] degreeMatrix) {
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
    public static double[][] transformData(double[][] laplacianMatrix, int k) {
        int n = laplacianMatrix.length;
        double[][] data = new double[k][n];
        RealMatrix laplacian = MatrixUtils.createRealMatrix(laplacianMatrix);
        EigenDecomposition eigen = new EigenDecomposition(laplacian);
        RealMatrix eigenvectors = eigen.getV();
        for (int i = 0; i < k; i++) {
            RealVector eigenvector = eigenvectors.getColumnVector(i);
            double[] component = eigenvector.toArray();
            for (int j = 0; j < n; j++) {
                data[i][j] = component[j];
            }
        }

        RealMatrix ans = laplacian.multiply(eigenvectors);
        System.out.println(ans);


        return data;
    }

    // 使用kmeans算法对新的数据点进行聚类
    public static int[] cluster(double[][] data, int k) {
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

    public static double[][] transpose(double[][] matrix) {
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


    public static int[] cluster(double[][] data1, int maxIterations, int[] centerId) {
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


    private static List<DoublePoint> toPointList(double[][] points) {
        List<DoublePoint> vectors = new ArrayList<>();
        for (double[] point : points) {
            DoublePoint newPoint = new DoublePoint(point);
            vectors.add(newPoint);
        }
        return vectors;
    }

    private static int[] chooseKNode(List<ModuleNode> aloneNode) {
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

    public static void main(String[] args) {
        double[][] num = {{1, 1, 2, 2, 10, 10, 11, 11, 20, 20, 21, 21}, {1, 2, 1, 2, 10, 11, 10, 11, 0, 1, 0, 1}, {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};

        FileGraphGenerator fileGraphGenerator = FileGraphGenerator.getInstance();
        ModuleGraphGenerator moduleGraphGenerator = ModuleGraphGenerator.getInstance();
        FileGraph fileGraph = FileGraph.getInstance();
        ModuleGraph moduleGraph = ModuleGraph.getInstance();
        File fileGraphDot = null, moduleGraphDot = null;
        try {
            fileGraphGenerator.generateFileGraphNode("D:\\workplace\\ddl\\毕设\\recoveryTool");
            fileGraphGenerator.generateFileGraphEdge("D:\\workplace\\ddl\\毕设\\recoveryTool");
            fileGraphDot = fileGraph.generateDot();
            moduleGraphGenerator.generateModuleGraph();
            moduleGraphDot = moduleGraph.generateDot();
            MutableGraph fileG = new Parser().read(fileGraphDot);
            Graphviz.fromGraph(fileG).render(Format.PNG).toFile(new File("file.png"));
            MutableGraph moduleG = new Parser().read(moduleGraphDot);
            Graphviz.fromGraph(moduleG).render(Format.PNG).toFile(new File("module.png"));
        } catch (IOException e) {
            e.printStackTrace();
        }

//        createModuleNodes();
        moduleGraph.sortNode();
        List<ModuleNode> aloneNode = moduleGraph.getAloneNode();
        // 构建图的节点、边和边权重信息
        List<ModuleNode> nodes = moduleGraph.getNodes();
        //有这么多非孤立的点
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

        // 使用kmeans算法对新的数据点进行聚类
        int[] labels = cluster(data, 1000, centerNodesId);

        // 输出聚类结果
        for (int i = 0; i < nodes.size(); i++) {
            if (i < labels.length) {
                ModuleNode node = nodes.get(i);
                System.out.println(node.getNodeName() + " belongs to cluster " + labels[i]);
            } else {
                ModuleNode node = nodes.get(i);
                System.out.println(node.getNodeName() + " is alone");
            }

        }

    }


    public static List<ModuleNode> createModuleNodes() {
        List<ModuleNode> ans = new ArrayList<ModuleNode>();
        List<ModuleEdge> ansE = new ArrayList<ModuleEdge>();

        // 创建顶点
        ModuleNode node1 = new ModuleNode("node1");
        ModuleNode node2 = new ModuleNode("node2");
        ModuleNode node3 = new ModuleNode("node3");
        ModuleNode node4 = new ModuleNode("node4");
        ModuleNode node5 = new ModuleNode("node5");
        ModuleNode node6 = new ModuleNode("node6");
        ans.add(node1);
        ans.add(node2);
        ans.add(node3);
        ans.add(node4);
        ans.add(node5);
        ans.add(node6);


// 创建边
        ModuleEdge edge1 = new ModuleEdge(200.0, node1, node2);
        ModuleEdge edge2 = new ModuleEdge(200.0, node2, node3);
        ModuleEdge edge3 = new ModuleEdge(200.0, node3, node1);
        ModuleEdge edge4 = new ModuleEdge(1.0, node1, node4);
        ModuleEdge edge5 = new ModuleEdge(200.0, node4, node5);
        ModuleEdge edge6 = new ModuleEdge(200.0, node5, node6);
        ModuleEdge edge7 = new ModuleEdge(200.0, node6, node4);
//        ModuleEdge edge8 = new ModuleEdge(1.0, node3, node2);
//        ModuleEdge edge9 = new ModuleEdge(1.0, node3, node4);
//        ModuleEdge edge10 = new ModuleEdge(1.0, node4, node3);
//        ModuleEdge edge11 = new ModuleEdge(1.0, node4, node5);
//        ModuleEdge edge12 = new ModuleEdge(1.0, node5, node4);
//        ModuleEdge edge13 = new ModuleEdge(1.0, node4, node6);
//        ModuleEdge edge14 = new ModuleEdge(1.0, node6, node4);
        ansE.add(edge1);
        ansE.add(edge2);
        ansE.add(edge3);
        ansE.add(edge4);
        ansE.add(edge5);
        ansE.add(edge6);
        ansE.add(edge7);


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

//        node3.addOutEdge(edge8);
//        node2.addInEdge(edge8);
//
//        node3.addOutEdge(edge9);
//        node4.addInEdge(edge9);
//
//        node4.addOutEdge(edge10);
//        node3.addInEdge(edge10);
//
//        node4.addOutEdge(edge11);
//        node5.addInEdge(edge11);
//
//        node5.addOutEdge(edge12);
//        node4.addInEdge(edge12);
//
//        node4.addOutEdge(edge13);
//        node6.addInEdge(edge13);
//
//        node6.addOutEdge(edge14);
//        node4.addInEdge(edge14);
        moduleGraph.setNodes(ans);
        moduleGraph.setEdges(ansE);
        return ans;
    }

}
