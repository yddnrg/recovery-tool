package recoveryTool.component.graph;

import recoveryTool.extractor.graph.DependencyType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ComponentEdge {
    private double weight = -1;
    private ComponentNode fromComponentNode;
    private ComponentNode toComponentNode;
    private Map<DependencyType, Integer> type;

    public ComponentEdge() {
        type = new HashMap<DependencyType, Integer>();
    }

    public ComponentEdge(double weight, ComponentNode fromNode, ComponentNode toNode) {
        this.fromComponentNode = fromNode;
        this.toComponentNode = toNode;
        this.weight = weight;
    }

    public ComponentEdge(ComponentEdge componentEdge) {
        this.weight = componentEdge.weight;
        this.fromComponentNode = componentEdge.fromComponentNode;
        this.toComponentNode = componentEdge.toComponentNode;
        this.type = componentEdge.type;
    }

    public void setWeight(double weight) {
        this.weight = weight;
    }

    public void setType(Map<DependencyType, Integer> type) {
        this.type = type;
    }

    public ComponentNode getFromComponentNode() {
        return fromComponentNode;
    }

    public ComponentNode getToComponentNode() {
        return toComponentNode;
    }

    public Map<DependencyType, Integer> getType() {
        return type;
    }


    public void setFromComponentNode(ComponentNode fromComponentNode) {
        this.fromComponentNode = fromComponentNode;
    }

    public void setToComponentNode(ComponentNode toComponentNode) {
        this.toComponentNode = toComponentNode;
    }


    public double getWeight() {
        if (this.weight != -1) {
            return this.weight;
        }
        double dirSim = jaccardDistance(this.fromComponentNode, this.toComponentNode);
        double dependencyCom = 0;
        for (DependencyType dependencyType : this.type.keySet()) {
            int count = this.type.get(dependencyType);
            dependencyCom += dependencyType.getWeight() * count;
        }
        dependencyCom /= Math.log(this.fromComponentNode.getValidLine());
        this.weight = dependencyCom * dirSim;
        return this.weight;
    }

    public double calculateWeight() {
        double dirSim = jaccardDistance(this.fromComponentNode, this.toComponentNode);
        double dependencyCom = 0;
        for (DependencyType dependencyType : this.type.keySet()) {
            int count = this.type.get(dependencyType);
            dependencyCom += dependencyType.getWeight() * count;
        }
        this.weight = dependencyCom * dirSim;
        return this.weight;
    }


    private double jaccardDistance(ComponentNode nodeA, ComponentNode nodeB) {
        List<String> pathA = nodeA.getPath();
        List<String> pathB = nodeB.getPath();
        double tot = 0, mix = 0;
        int i;
        for (i = 0; i < pathA.size() && i < pathB.size(); i++) {
            if (!pathA.get(i).equals(pathB.get(i))) {
                mix = i;
                tot = pathA.size() + pathB.size() - mix;
                break;
            }
        }
        if (mix == 0) {
            if (tot == 0) {
                if (pathA.size() == pathB.size()) {
                    return 1;
                } else {
                    return pathA.size() < pathB.size() ? (double) pathA.size() / (double) pathB.size() : (double) pathB.size() / (double) pathA.size();
                }
            } else {
                if (i == 0) {
                    return 1 / ((double) (pathA.size() + pathB.size() + 1));
                }
            }
        }
        return mix / tot;


    }


}

