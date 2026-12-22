package evolution;

import evolution.Genome.Stimulus;

import java.util.List;
import java.util.Locale;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextArea;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** The bacteria anchored in the inspection square and the whole genome of the chosen one. */
final class Inspector extends VBox {
    private static final String STYLE = "-fx-font-family: 'Monospaced'; -fx-font-size: 10px;";

    private final Label title = new Label();
    private final ListView<Organism> list = new ListView<>();
    private final TextArea detail = new TextArea();

    Inspector() {
        super(6);
        list.setPrefHeight(150);
        list.setMinHeight(150);
        list.setStyle(STYLE);
        list.setPlaceholder(new Label("No bacteria in the square"));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Organism organism, boolean empty) {
                super.updateItem(organism, empty);
                setText(empty || organism == null ? null : summary(organism));
            }
        });
        list.getSelectionModel().selectedItemProperty().addListener(
                (property, old, selected) -> detail.setText(selected == null ? "" : describe(selected)));
        detail.setEditable(false);
        detail.setWrapText(true);
        detail.setStyle(STYLE);
        VBox.setVgrow(detail, Priority.ALWAYS);
        getChildren().addAll(title, list, detail);
    }

    /** Lists these bacteria, keeping the chosen one if it is still among them. */
    void show(List<Organism> organisms) {
        Organism chosen = list.getSelectionModel().getSelectedItem();
        title.setText(organisms.size() + " bacteria in the square");
        list.getItems().setAll(organisms);
        list.getSelectionModel().clearSelection();
        if (organisms.contains(chosen)) {
            list.getSelectionModel().select(chosen);
        } else {
            list.getSelectionModel().selectFirst();
        }
    }

    private static String summary(Organism o) {
        return String.format(Locale.ROOT, "#%d (%d,%d) E%d %s", o.id, o.x, o.y, Math.round(o.energy), shares(o));
    }

    private static String shares(Organism o) {
        return String.format(Locale.ROOT, "Y%.2f G%.2f B%.2f C%.2f", o.genome.getPlantShare(Genome.YELLOW_GENE),
                o.genome.getPlantShare(Genome.GREEN_GENE), o.genome.getPlantShare(Genome.BLUE_GENE), o.carnivore);
    }

    private static String describe(Organism o) {
        StringBuilder text = new StringBuilder();
        text.append(String.format(Locale.ROOT, "id %d   father %d   mother %d%n", o.id, o.fatherId, o.motherId));
        text.append(String.format(Locale.ROOT, "cell (%d, %d)   energy %d   heading %s%n", o.x, o.y,
                Math.round(o.energy), Direction.getName(o.direction)));
        text.append(o.kind.name().toLowerCase(Locale.ROOT)).append(o.flagellated ? ", flagellated" : "").append('\n');
        text.append(shares(o)).append("\n\n");
        text.append("plants ").append(o.genome.writePlants()).append('\n');
        text.append("diet   ").append(o.genome.writeDiet()).append("\n\n");
        for (Stimulus stimulus : Stimulus.READING) {
            Chromosome chromosome = o.genome.get(stimulus);
            text.append(String.format("%-10s", stimulus.name()));
            if (chromosome.size() == 0) {
                text.append('-');
            }
            for (int i = 0; i < chromosome.size(); i++) {
                text.append(i == 0 ? "" : " ").append(chromosome.get(i).getCode());
            }
            text.append('\n');
        }
        return text.toString();
    }
}
