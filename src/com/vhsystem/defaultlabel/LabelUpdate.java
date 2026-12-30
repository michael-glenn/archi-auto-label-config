package com.vhsystem.defaultlabel;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.gef.commands.CommandStack;
import org.eclipse.gef.commands.CompoundCommand;

import com.archimatetool.editor.model.commands.FeatureCommand;
import com.archimatetool.model.IArchimateModel;
import com.archimatetool.model.IDiagramModel;
import com.archimatetool.model.IDiagramModelArchimateObject;

/**
 * Finds the existing diagram objects affected by a change of default labels, and updates them.
 * Each model is updated by one command, so the update can be undone and marks the model as unsaved.
 */
public class LabelUpdate {

    private record Item(IDiagramModelArchimateObject object, String newLabel) { }

    private final Map<IArchimateModel, List<Item>> standardItems = new LinkedHashMap<>();
    private final Map<IArchimateModel, List<Item>> customItems = new LinkedHashMap<>();

    /**
     * @param changes new label ("" for none) for each type that changed; other types are not touched
     * @param manager still holding the old default labels
     */
    public LabelUpdate(List<IArchimateModel> models, Map<Class<?>, String> changes, LabelManager manager) {
        for (IArchimateModel model : models) {
            for (IDiagramModel diagram : model.getDiagramModels()) {
                for (Iterator<EObject> iter = diagram.eAllContents(); iter.hasNext();) {
                    if (iter.next() instanceof IDiagramModelArchimateObject object && object.getArchimateElement() != null) {
                        Class<?> type = LabelManager.getType(object.getArchimateElement());
                        String newLabel = changes.get(type);
                        String label = LabelManager.getLabel(object);
                        if (newLabel != null && !newLabel.equals(label)) {
                            boolean custom = !label.isEmpty() && !label.equals(manager.getDefaultLabel(type))
                                    && !label.equals(LabelManager.STANDARD_LABEL) && !label.equals(LabelManager.LEGACY_LABEL);
                            (custom ? customItems : standardItems).computeIfAbsent(model, m -> new ArrayList<>())
                                    .add(new Item(object, newLabel));
                        }
                    }
                }
            }
        }
    }

    /** Number of objects with no label or a default label */
    public int getStandardCount() {
        return count(standardItems);
    }

    /** Number of objects whose label was customized */
    public int getCustomCount() {
        return count(customItems);
    }

    private static int count(Map<IArchimateModel, List<Item>> items) {
        return items.values().stream().mapToInt(List::size).sum();
    }

    public void execute(boolean includeCustom) {
        Map<IArchimateModel, CompoundCommand> commands = new LinkedHashMap<>();
        addCommands(commands, standardItems);
        if (includeCustom) {
            addCommands(commands, customItems);
        }
        commands.forEach((model, command) -> ((CommandStack) model.getAdapter(CommandStack.class)).execute(command));
    }

    private static void addCommands(Map<IArchimateModel, CompoundCommand> commands, Map<IArchimateModel, List<Item>> items) {
        items.forEach((model, list) -> {
            CompoundCommand command = commands.computeIfAbsent(model, m -> new CompoundCommand("Update labels"));
            for (Item item : list) {
                command.add(new FeatureCommand("Update label", item.object(), LabelManager.LABEL_FEATURE, item.newLabel(), ""));
            }
        });
    }
}
