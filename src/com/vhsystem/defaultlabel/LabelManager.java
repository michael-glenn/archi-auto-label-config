package com.vhsystem.defaultlabel;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.WeakHashMap;

import org.eclipse.core.runtime.ILog;
import org.eclipse.emf.common.notify.Notification;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EClassifier;
import org.eclipse.swt.widgets.Display;

import com.archimatetool.editor.model.IEditorModelManager;
import com.archimatetool.model.IArchimateElement;
import com.archimatetool.model.IArchimatePackage;
import com.archimatetool.model.IDiagramModelArchimateObject;

/**
 * Holds the default label for each ArchiMate element type and applies it to new diagram objects.
 *
 * A type with no entry in the label map has no default label. Labels are held with "\n" line endings.
 */
public class LabelManager {

    /** Archi's name for the feature that stores a label expression */
    public static final String LABEL_FEATURE = "labelExpression";

    /** Built-in default: the specialization, if there is one, above the name */
    public static final String STANDARD_LABEL = "${if:${specialization}:<<${specialization}>>\n}${name}";

    /** Built-in default up to 1.0.1, which showed "<<>>" on elements with no specialization */
    public static final String LEGACY_LABEL = "<<${specialization}>>\n${name}";

    private final File configFile;
    private final Set<Class<?>> elementTypes = findElementTypes();
    private final Map<Class<?>, String> labels = new HashMap<>();

    /**
     * Objects that have been taken out of a diagram. If one comes back it was moved, or its deletion
     * was undone, so it is not new and its label is left alone.
     */
    private final Set<Object> removedObjects = Collections.newSetFromMap(new WeakHashMap<>());

    public LabelManager(File configFile) {
        this.configFile = configFile;
        load();
    }

    /**
     * Asks Archi for its element types, so that types added or dropped by an Archi release can't break the plugin
     */
    private static Set<Class<?>> findElementTypes() {
        Set<Class<?>> types = new LinkedHashSet<>();
        EClass elementClass = IArchimatePackage.eINSTANCE.getArchimateElement();
        for (EClassifier classifier : IArchimatePackage.eINSTANCE.getEClassifiers()) {
            if (classifier instanceof EClass eClass && !eClass.isAbstract() && !eClass.isInterface()
                    && elementClass.isSuperTypeOf(eClass)) {
                types.add(eClass.getInstanceClass());
            }
        }
        return Collections.unmodifiableSet(types);
    }

    public Set<Class<?>> getElementTypes() {
        return elementTypes;
    }

    /** The type (such as IBusinessActor) of an element */
    public static Class<?> getType(IArchimateElement element) {
        return element.eClass().getInstanceClass();
    }

    /** The default label for a type, or "" if it has none */
    public String getDefaultLabel(Class<?> type) {
        return labels.getOrDefault(type, "");
    }

    /** Sets several default labels and saves them. An empty label means no default. */
    public void setDefaultLabels(Map<Class<?>, String> newLabels) throws IOException {
        Map<Class<?>, String> oldLabels = new HashMap<>(labels);
        newLabels.forEach(this::put);
        try {
            save();
        }
        catch (IOException ex) {
            labels.clear();
            labels.putAll(oldLabels);
            throw ex;
        }
    }

    private void put(Class<?> type, String label) {
        String normalized = normalize(label);
        if (normalized.isEmpty()) {
            labels.remove(type);
        }
        else {
            labels.put(type, normalized);
        }
    }

    /** Trims a label and gives it "\n" line endings */
    public static String normalize(String label) {
        return label == null ? "" : label.replace("\r\n", "\n").replace('\r', '\n').trim();
    }

    private void load() {
        for (Class<?> type : elementTypes) {
            labels.put(type, STANDARD_LABEL);
        }

        if (!configFile.exists()) {
            return;
        }

        Properties props = new Properties();
        try (FileInputStream in = new FileInputStream(configFile)) {
            props.load(in);
        }
        catch (IOException | IllegalArgumentException ex) {
            ILog.of(LabelManager.class).error("Could not read the default labels", ex);
            return;
        }

        for (Class<?> type : elementTypes) {
            String label = props.getProperty(type.getName());
            if (label != null) {
                // An empty value was cleared by the user. The old built-in label is upgraded.
                put(type, LEGACY_LABEL.equals(normalize(label)) ? STANDARD_LABEL : label);
            }
        }
    }

    private void save() throws IOException {
        Properties props = new Properties();
        for (Class<?> type : elementTypes) {
            // Cleared types are saved as empty so that they stay cleared
            props.setProperty(type.getName(), getDefaultLabel(type));
        }
        try (FileOutputStream out = new FileOutputStream(configFile)) {
            props.store(out, "Default Labels Configuration");
        }
    }

    /** "IBusinessActor" becomes "Business Actor" */
    public static String getFriendlyClassName(Class<?> clazz) {
        return clazz.getSimpleName().replaceFirst("^I(?=[A-Z])", "").replaceAll("([A-Z])", " $1").trim();
    }

    void registerModelListener() {
        IEditorModelManager.INSTANCE.addPropertyChangeListener(evt -> {
            if (IEditorModelManager.PROPERTY_ECORE_EVENT.equals(evt.getPropertyName())
                    && evt.getNewValue() instanceof Notification notification) {
                handleNotification(notification);
            }
        });
    }

    void handleNotification(Notification notification) {
        switch (notification.getEventType()) {
            case Notification.REMOVE -> markRemoved(notification.getOldValue());
            case Notification.REMOVE_MANY -> {
                if (notification.getOldValue() instanceof Collection<?> objects) {
                    objects.forEach(this::markRemoved);
                }
            }
            case Notification.ADD -> objectAdded(notification.getNewValue());
            case Notification.ADD_MANY -> {
                if (notification.getNewValue() instanceof Collection<?> objects) {
                    List.copyOf(objects).forEach(this::objectAdded);
                }
            }
            default -> { }
        }
    }

    private void markRemoved(Object object) {
        if (object instanceof IDiagramModelArchimateObject) {
            removedObjects.add(object);
        }
    }

    private void objectAdded(Object object) {
        if (object instanceof IDiagramModelArchimateObject diagramObject && !removedObjects.contains(object)) {
            // Wait until Archi has finished creating the object
            Display.getDefault().asyncExec(() -> applyDefaultLabel(diagramObject));
        }
    }

    /** Gives an object its default label, unless it already has a label */
    void applyDefaultLabel(IDiagramModelArchimateObject diagramObject) {
        IArchimateElement element = diagramObject.getArchimateElement();
        if (element == null || diagramObject.eContainer() == null || !getLabel(diagramObject).isEmpty()) {
            return;
        }
        String label = getDefaultLabel(getType(element));
        if (!label.isEmpty()) {
            diagramObject.getFeatures().putString(LABEL_FEATURE, label);
        }
    }

    /** An object's own label expression, or "" if it has none */
    public static String getLabel(IDiagramModelArchimateObject diagramObject) {
        return normalize(diagramObject.getFeatures().getString(LABEL_FEATURE, ""));
    }
}
