package recoveryTool.extractor.graph;

import java.util.List;
import java.util.Map;


public class FileEdge {
    private double weight = -1;
    private FileNode fromFileNode;
    private FileNode toFileNode;
    private Map<DependencyType, Integer> type;


    public void setFromNode(FileNode fromFileNode) {
        this.fromFileNode = fromFileNode;
    }

    public void setToNode(FileNode toFileNode) {
        this.toFileNode = toFileNode;
    }

    public void setType(Map<DependencyType, Integer> type) {
        this.type = type;
    }

    public FileNode getFromFileNode() {
        return fromFileNode;
    }

    public FileNode getToFileNode() {
        return toFileNode;
    }

    public Map<DependencyType, Integer> getType() {
        return type;
    }

    public double getWeight() {
        if (this.weight != -1) {
            return this.weight;
        }
        double dirSim = jaccardDistance(this.fromFileNode, this.toFileNode);
        double dependencyCom = 0;
        for (DependencyType dependencyType : this.type.keySet()) {
            int count = this.type.get(dependencyType);
            dependencyCom += dependencyType.getWeight() * count;
        }
        dependencyCom /= Math.log(this.fromFileNode.getValidLine());
        this.weight = dependencyCom * dirSim;
        return this.weight;
    }

    private double jaccardDistance(FileNode nodeA, FileNode nodeB) {
        List<String> pathA = nodeA.getPath();
        List<String> pathB = nodeB.getPath();
        double tot = 0, mix = 0;
        for (int i = 0; i < pathA.size() && i < pathB.size(); i++) {
            if (!pathA.get(i).equals(pathB.get(i))) {
                mix = i;
                tot = pathA.size() + pathB.size() - mix;
                break;
            }
        }
        if (tot == 0 && mix == 0) {
            if (pathA.size() == pathB.size()) {
                return 1;
            } else {
                return pathA.size() < pathB.size() ? (double) pathA.size() / (double) pathB.size() : (double) pathB.size() / (double) pathA.size();
            }
        }
        return mix / tot;
    }
}
