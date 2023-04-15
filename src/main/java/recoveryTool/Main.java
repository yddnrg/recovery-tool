package recoveryTool;

import java.io.File;
import java.io.IOException;
import guru.nidi.graphviz.engine.Format;
import guru.nidi.graphviz.engine.Graphviz;
import guru.nidi.graphviz.model.MutableGraph;
import recoveryTool.component.ComponentGraphGenerator;
import recoveryTool.component.graph.ComponentGraph;
import recoveryTool.extractor.FileGraphGenerator;
import recoveryTool.extractor.graph.FileGraph;
import recoveryTool.module.ModuleGraphGenerator;
import recoveryTool.module.graph.ModuleGraph;


import guru.nidi.graphviz.parse.Parser;

public class Main {
    public static void main(String[] args) {
        FileGraphGenerator fileGraphGenerator = FileGraphGenerator.getInstance();
        ModuleGraphGenerator moduleGraphGenerator = ModuleGraphGenerator.getInstance();
        ComponentGraphGenerator componentGraphGenerator = ComponentGraphGenerator.getInstance();
        FileGraph fileGraph = FileGraph.getInstance();
        ModuleGraph moduleGraph = ModuleGraph.getInstance();
        ComponentGraph componentGraph = ComponentGraph.getInstance();
        File fileGraphDot = null, moduleGraphDot = null, componentGraphDot = null;
        try {
            fileGraphGenerator.generateFileGraphNode("D:\\workplace\\ddl\\毕设\\recoveryTool");
            fileGraphGenerator.generateFileGraphEdge("D:\\workplace\\ddl\\毕设\\recoveryTool");
            fileGraphDot = fileGraph.generateDot();
            MutableGraph fileG = new Parser().read(fileGraphDot);
            Graphviz.fromGraph(fileG).render(Format.PNG).toFile(new File("file.png"));

            moduleGraphGenerator.generateModuleGraph();
            moduleGraphDot = moduleGraph.generateDot();
            MutableGraph moduleG = new Parser().read(moduleGraphDot);
            Graphviz.fromGraph(moduleG).render(Format.PNG).toFile(new File("module.png"));

            componentGraphGenerator.generateComponentGraph();
            componentGraphDot=componentGraph.generateDot();
            MutableGraph componentG = new Parser().read(componentGraphDot);
            Graphviz.fromGraph(componentG).render(Format.PNG).toFile(new File("component.png"));

            componentGraph.generateXML("recoveryTool","recoveryTool.xml");

        } catch (IOException e) {
            e.printStackTrace();
        }


    }

}
