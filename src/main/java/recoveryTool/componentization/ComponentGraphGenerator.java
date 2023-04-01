package recoveryTool.componentization;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.math3.linear.EigenDecomposition;
import org.apache.commons.math3.linear.MatrixUtils;
import org.apache.commons.math3.linear.RealMatrix;
import org.apache.commons.math3.linear.RealVector;
import org.apache.commons.math3.ml.clustering.Cluster;
import org.apache.commons.math3.ml.clustering.KMeansPlusPlusClusterer;
import recoveryTool.modularity.graph.ModuleEdge;
import recoveryTool.modularity.graph.ModuleNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;


public class ComponentGraphGenerator {


    // 根据边的权值构建图的相似度矩阵
    public static double[][] buildSimilarityMatrix(List<ModuleNode> nodes) {
        int n = nodes.size();
        double[][] similarityMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                ModuleNode node1 = nodes.get(i);
                ModuleNode node2 = nodes.get(j);
                double similarity = computeSimilarity(node1, node2);
                similarityMatrix[i][j] = similarity;
                similarityMatrix[j][i] = similarity;
            }
        }
        return similarityMatrix;
    }

    // 计算两个节点之间的相似度
    public static double computeSimilarity(ModuleNode node1, ModuleNode node2) {
        double similarity = 0.0;
        List<ModuleEdge> inEdges1 = node1.getInModuleEdges();
        List<ModuleEdge> outEdges1 = node1.getOutModuleEdges();
        List<ModuleEdge> inEdges2 = node2.getInModuleEdges();
        List<ModuleEdge> outEdges2 = node2.getOutModuleEdges();
        int commonInDegree = countCommonInDegree(inEdges1, inEdges2);
        int commonOutDegree = countCommonOutDegree(outEdges1, outEdges2);
        int totalDegree = inEdges1.size() + inEdges2.size() + outEdges1.size() + outEdges2.size();
        if (totalDegree > 0) {
            similarity = (double) (commonInDegree + commonOutDegree) / (double) totalDegree;
        }
        return similarity;
    }

    // 统计两个节点的入度共同的数量
    public static int countCommonInDegree(List<ModuleEdge> inEdges1, List<ModuleEdge> inEdges2) {
        int count = 0;
        for (ModuleEdge inEdge1 : inEdges1) {
            for (ModuleEdge inEdge2 : inEdges2) {
                if (inEdge1.getFromModuleNode().equals(inEdge2.getFromModuleNode())) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    // 统计两个节点的出度共同的数量
    public static int countCommonOutDegree(List<ModuleEdge> outEdges1, List<ModuleEdge> outEdges2) {
        int count = 0;
        for (ModuleEdge outEdge1 : outEdges1) {
            for (ModuleEdge outEdge2 : outEdges2) {
                if (outEdge1.getToModuleNode().equals(outEdge2.getToModuleNode())) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    // 构建拉普拉斯矩阵
    public static double[][] buildLaplacianMatrix(double[][] similarityMatrix) {
        int n = similarityMatrix.length;
        double[][] laplacianMatrix = new double[n][n];
        for (int i = 0; i < n; i++) {
            double sum = 0.0;
            for (int j = 0; j < n; j++) {
                sum += similarityMatrix[i][j];
            }
            laplacianMatrix[i][i] = sum;
        }
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (i != j) {
                    laplacianMatrix[i][j] = -similarityMatrix[i][j];
                }
            }
        }
        return laplacianMatrix;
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
        return data;
    }

    // 使用kmeans算法对新的数据点进行聚类
    public static int[] cluster(double[][] data, int k) {
        int n = data[0].length;
        KMeansPlusPlusClusterer<double[]> kmeans = new KMeansPlusPlusClusterer<>(k, 1000);
        List<Cluster<double[]>> clusters = kmeans.cluster(Arrays.asList(data));
        int[] labels = new int[n];
        for (int i = 0; i < clusters.size(); i++) {
            Cluster<double[]> cluster = clusters.get(i);
            List<double[]> points = cluster.getPoints();
            for (int j = 0; j < points.size(); j++) {
                double[] point = points.get(j);
                int index = ArrayUtils.indexOf(data, point);
                labels[index] = i;
            }
        }
        return labels;
    }

    public static void main(String[] args) {
        // 构建图的节点、边和边权重信息
        List<ModuleNode> nodes = new ArrayList<>();
        //...

        // 根据边的权值构建图的相似度矩阵
        double[][] similarityMatrix = buildSimilarityMatrix(nodes);

        // 构建拉普拉斯矩阵
        double[][] laplacianMatrix = buildLaplacianMatrix(similarityMatrix);

        // 对拉普拉斯矩阵进行特征值分解，并将前k个特征向量作为新的数据点
        int k = 3;
        double[][] data = transformData(laplacianMatrix, k);

        // 使用kmeans算法对新的数据点进行聚类
        int[] labels = cluster(data, k);

        // 输出聚类结果
        for (int i = 0; i < nodes.size(); i++) {
            ModuleNode node = nodes.get(i);
            System.out.println(node.getNodeName() + " belongs to cluster " + labels[i]);
        }
    }

}
