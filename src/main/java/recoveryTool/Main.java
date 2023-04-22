package recoveryTool;

import recoveryTool.component.ComponentGraphGenerator;
import recoveryTool.extractor.FileGraphGenerator;
import recoveryTool.module.ModuleGraphGenerator;

import static recoveryTool.extractor.graph.FileGraph.CPlus;
import static recoveryTool.extractor.graph.FileGraph.JAVA;


public class Main {
    public static void main(String[] args) {
        FileGraphGenerator fileGraphGenerator = FileGraphGenerator.getInstance();
        ModuleGraphGenerator moduleGraphGenerator = ModuleGraphGenerator.getInstance();
        ComponentGraphGenerator componentGraphGenerator = ComponentGraphGenerator.getInstance();


        fileGraphGenerator.generateFileGraph("openssh-portable","D:\\workplace\\ddl\\毕设\\test\\openssh-portable", "D:\\workplace\\ddl\\毕设\\test\\openssh-portable", CPlus, -1);

        moduleGraphGenerator.generateModuleGraph();

        componentGraphGenerator.generateComponentGraph();
    }

}
