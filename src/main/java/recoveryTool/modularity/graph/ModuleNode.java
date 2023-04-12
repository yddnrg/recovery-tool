package recoveryTool.modularity.graph;

import recoveryTool.extractor.graph.FileNode;

import java.util.ArrayList;
import java.util.List;

public class ModuleNode {
    private String nodeName;
    private List<ModuleEdge> inModuleEdges;
    private List<ModuleEdge> outModuleEdges;
    private List<FileNode> includedFiles;
    private List<String> path;//相对于项目根目录的公共父目录路径
    private String fullPath;//子图的公共绝对路径
    private int validLine = 0;
    private double weight = -1;


    public ModuleNode() {
        this.inModuleEdges = new ArrayList<ModuleEdge>();
        this.outModuleEdges = new ArrayList<ModuleEdge>();
    }

    public ModuleNode(String name) {
        this.nodeName = name;
        this.inModuleEdges = new ArrayList<ModuleEdge>();
        this.outModuleEdges = new ArrayList<ModuleEdge>();
    }

    public double getWeight() {
        if (this.weight != -1) {
            return this.weight;
        }
        weight = 0;
        for (ModuleEdge edge : this.getOutModuleEdges()) {
            weight += edge.getWeight();
        }
        for (ModuleEdge edge : this.getInModuleEdges()) {
            weight += edge.getWeight();
        }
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

    public List<ModuleEdge> getInModuleEdges() {
        return inModuleEdges;
    }

    public List<ModuleEdge> getOutModuleEdges() {
        return outModuleEdges;
    }

    public List<FileNode> getIncludedFiles() {
        return includedFiles;
    }

    public List<String> getPath() {
        return path;
    }

    public String getFullPath() {
        return fullPath;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public void setInFileEdges(List<ModuleEdge> inFileEdges) {
        this.inModuleEdges = inFileEdges;
    }

    public void setOutModuleEdges(List<ModuleEdge> outModuleEdges) {
        this.outModuleEdges = outModuleEdges;
    }

    public void setIncludedFiles(List<FileNode> includedFiles) {
        this.includedFiles = includedFiles;
    }

    public void setPath(List<String> path) {
        this.path = path;
    }

    public void setFullPath(String fullPath) {
        this.fullPath = fullPath;
    }

    public void addOutEdge(ModuleEdge edge1) {
        this.outModuleEdges.add(edge1);
    }

    public void addInEdge(ModuleEdge edge1) {
        this.inModuleEdges.add(edge1);
    }

    public void setInModuleEdges(List<ModuleEdge> inModuleEdges) {
        this.inModuleEdges = inModuleEdges;
    }
}

