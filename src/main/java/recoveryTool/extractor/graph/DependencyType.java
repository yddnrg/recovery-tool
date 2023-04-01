package recoveryTool.extractor.graph;

public enum DependencyType {

    Include(1),
    Import(1),
    Call(2),
    Parameter(2),
    Return(2),
    Instantiation(2),
    DeclarationType(2),
    OtherAssociation(3);

    private final int weight;
    private DependencyType(int weight){
        this.weight = weight;
    }
    public int getWeight(){return this.weight;}

}
