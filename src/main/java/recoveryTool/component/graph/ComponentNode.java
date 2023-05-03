package recoveryTool.component.graph;

import recoveryTool.extractor.graph.FileNode;
import recoveryTool.module.graph.ModuleNode;

import java.util.ArrayList;
import java.util.List;

public class ComponentNode {
    private String nodeName;
    private List<ComponentEdge> inComponentEdges;
    private List<ComponentEdge> outComponentEdges;
    private List<ModuleNode> includedModules;
    private List<String> path;//相对于项目根目录的公共父目录路径
    private String fullPath;//子图的公共绝对路径
    private int validLine = 0;
    private double weight = -1;
    private double weightForClustering = -1;


    public ComponentNode() {
        this.inComponentEdges = new ArrayList<ComponentEdge>();
        this.outComponentEdges = new ArrayList<ComponentEdge>();
    }

    public ComponentNode(ComponentNode componentNode) {
        this.inComponentEdges = componentNode.inComponentEdges;
        this.outComponentEdges = componentNode.outComponentEdges;
        this.includedModules = componentNode.includedModules;
        this.nodeName = componentNode.nodeName;
        this.path = componentNode.path;
        this.validLine = componentNode.validLine;
        this.weight = componentNode.weight;
        this.weightForClustering = componentNode.weightForClustering;
    }

    public ComponentNode(String name) {
        this.nodeName = name;
        this.inComponentEdges = new ArrayList<ComponentEdge>();
        this.outComponentEdges = new ArrayList<ComponentEdge>();
    }

    public double getValueWeight() {
        if (this.weight != -1) {
            return this.weight;
        }
        weight = 0;
        for (ComponentEdge edge : this.getOutComponentEdges()) {
            weight += edge.getWeight();
        }
        for (ComponentEdge edge : this.getInComponentEdges()) {
            weight += edge.getWeight();
        }
        return this.weight;
    }

    public double getWeightForPreprocess() {
        if (this.weight != -1) {
            return this.weight;
        }
        weight = this.getOutComponentEdges().size() + this.getInComponentEdges().size();
        return this.weight;
    }

    public int getValidLine() {
        return validLine;
    }

    public void setValidLine(int validLine) {
        this.validLine = validLine;
    }

    public String getNodeName() {
        return nodeName;
    }

    public List<ComponentEdge> getInComponentEdges() {
        return inComponentEdges;
    }

    public List<ComponentEdge> getOutComponentEdges() {
        return outComponentEdges;
    }

    public List<ModuleNode> getIncludedModules() {
        return includedModules;
    }

    public List<String> getPath() {
        return path;
    }


    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public void setOutComponentEdges(List<ComponentEdge> outComponentEdges) {
        this.outComponentEdges = outComponentEdges;
    }

    public void setIncludedModules(List<ModuleNode> includedModules) {
        this.includedModules = includedModules;
    }

    public void setPath(List<String> path) {
        this.path = path;
    }


    public void setInComponentEdges(List<ComponentEdge> inComponentEdges) {
        this.inComponentEdges = inComponentEdges;
    }

    public void addOutEdge(ComponentEdge edge1) {
        this.outComponentEdges.add(edge1);
    }

    public void addInEdge(ComponentEdge edge1) {
        this.inComponentEdges.add(edge1);
    }

    public List<FileNode> getIncludedFiles() {
        List<FileNode> fileNodes = new ArrayList<>();

        for (ModuleNode moduleNode : this.getIncludedModules()) {
            for (FileNode fileNode : moduleNode.getIncludedFiles())
                fileNodes.add(fileNode);
        }

        return fileNodes;
    }

    public double getWeightForClustering() {
        return weightForClustering;
    }

    public void setWeightForClustering(double weightForClustering) {
        this.weightForClustering = weightForClustering;
    }
}

