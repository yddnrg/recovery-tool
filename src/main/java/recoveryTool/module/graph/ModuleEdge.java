package recoveryTool.module.graph;

import recoveryTool.extractor.graph.DependencyType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ModuleEdge {
    private double weight = -1;
    private ModuleNode fromModuleNode;
    private ModuleNode toModuleNode;
    private Map<DependencyType, Integer> type;

    public ModuleEdge() {
        type = new HashMap<DependencyType, Integer>();
    }

    public ModuleEdge(double weight, ModuleNode fromNode, ModuleNode toNode) {
        this.fromModuleNode = fromNode;
        this.toModuleNode = toNode;
        this.weight = weight;
    }

    public ModuleNode getFromModuleNode() {
        return fromModuleNode;
    }

    public ModuleNode getToModuleNode() {
        return toModuleNode;
    }

    public Map<DependencyType, Integer> getType() {
        return type;
    }


    public void setFromModuleNode(ModuleNode fromModuleNode) {
        this.fromModuleNode = fromModuleNode;
    }

    public void setToModuleNode(ModuleNode toModuleNode) {
        this.toModuleNode = toModuleNode;
    }


    public double getWeight() {
        if (this.weight != -1) {
            return this.weight;
        }
        double dirSim = jaccardDistance(this.fromModuleNode, this.toModuleNode);
        double dependencyCom = 0;
        for (DependencyType dependencyType : this.type.keySet()) {
            int count = this.type.get(dependencyType);
            dependencyCom += dependencyType.getWeight() * count;
        }
        dependencyCom /= Math.log(this.fromModuleNode.getValidLine());
        this.weight = dependencyCom * dirSim;
        return this.weight;
    }

    public double calculateWeight() {
        double dirSim = jaccardDistance(this.fromModuleNode, this.toModuleNode);
        double dependencyCom = 0;
        for (DependencyType dependencyType : this.type.keySet()) {
            int count = this.type.get(dependencyType);
            dependencyCom += dependencyType.getWeight() * count;
        }
        this.weight = dependencyCom * dirSim;
        return this.weight;
    }


    private double jaccardDistance(ModuleNode nodeA, ModuleNode nodeB) {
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
        double ans = -1;
        if (mix == 0) {
            if (tot == 0) {
                if (pathA.size() == pathB.size()) {
                    ans = 1;
                } else {
                    ans = pathA.size() < pathB.size() ? (double) pathA.size() / (double) pathB.size() : (double) pathB.size() / (double) pathA.size();
                }
            } else {
                if (i == 0) {
                    ans = 1 / ((double) (pathA.size() + pathB.size() + 1));
                }
            }
        } else {
            ans = mix / tot;
        }
        if (ans < 1e-12) {
            ans = ans;
        }
        return ans;
    }
}

