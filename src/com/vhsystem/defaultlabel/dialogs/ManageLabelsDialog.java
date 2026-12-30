package com.vhsystem.defaultlabel.dialogs;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.MessageDialogWithToggle;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.CellEditor;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.EditingSupport;
import org.eclipse.jface.viewers.TableViewer;
import org.eclipse.jface.viewers.TableViewerColumn;
import org.eclipse.jface.viewers.TextCellEditor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.Text;

import com.archimatetool.editor.model.IEditorModelManager;
import com.vhsystem.defaultlabel.LabelManager;
import com.vhsystem.defaultlabel.LabelUpdate;

/**
 * Dialog to manage default labels. Nothing is saved or updated until OK is pressed.
 */
public class ManageLabelsDialog extends Dialog {

    private final LabelManager labelManager;
    private final List<LabelEntry> entries = new ArrayList<>();
    private TableViewer viewer;
    private Text allTypesText;

    public ManageLabelsDialog(Shell parentShell, LabelManager labelManager) {
        super(parentShell);
        this.labelManager = labelManager;
        setShellStyle(SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL | SWT.RESIZE | SWT.MAX);

        for (Class<?> type : labelManager.getElementTypes()) {
            entries.add(new LabelEntry(type, labelManager.getDefaultLabel(type)));
        }
        entries.sort(Comparator.comparing(entry -> entry.typeName, String.CASE_INSENSITIVE_ORDER));
    }

    @Override
    protected void configureShell(Shell newShell) {
        super.configureShell(newShell);
        newShell.setText("Manage Default Labels");
    }

    @Override
    protected Point getInitialSize() {
        return new Point(760, 600);
    }

    @Override
    protected Control createDialogArea(Composite parent) {
        Composite container = (Composite) super.createDialogArea(parent);
        ((GridLayout) container.getLayout()).numColumns = 3;

        createWrappedLabel(container, "New elements added to a diagram get the default label for their type. "
                + "Double-click a label to edit it, and use \\n for a new line. Leave it empty for no default label.");

        new Label(container, SWT.NONE).setText("Same label for all types:");

        allTypesText = new Text(container, SWT.BORDER | SWT.SINGLE);
        allTypesText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        allTypesText.setText(escape(LabelManager.STANDARD_LABEL));

        Button allTypesButton = new Button(container, SWT.PUSH);
        allTypesButton.setText("Apply to All Types");
        allTypesButton.addSelectionListener(SelectionListener.widgetSelectedAdapter(e -> applyToAllTypes()));

        allTypesText.addModifyListener(e -> allTypesButton.setEnabled(!allTypesText.getText().isBlank()));

        // Enter applies the label to all types rather than pressing OK
        allTypesText.addTraverseListener(e -> {
            if (e.detail == SWT.TRAVERSE_RETURN) {
                e.doit = false;
                applyToAllTypes();
            }
        });

        createTable(container);
        return container;
    }

    private void createWrappedLabel(Composite parent, String text) {
        Label label = new Label(parent, SWT.WRAP);
        label.setText(text);
        GridData gd = new GridData(SWT.FILL, SWT.CENTER, true, false, 3, 1);
        gd.widthHint = 600;
        label.setLayoutData(gd);
    }

    private void createTable(Composite parent) {
        Table table = new Table(parent, SWT.BORDER | SWT.FULL_SELECTION);
        table.setHeaderVisible(true);
        table.setLinesVisible(true);
        GridData gd = new GridData(SWT.FILL, SWT.FILL, true, true, 3, 1);
        gd.heightHint = 350;
        table.setLayoutData(gd);

        viewer = new TableViewer(table);

        TableViewerColumn typeColumn = new TableViewerColumn(viewer, SWT.NONE);
        typeColumn.getColumn().setWidth(220);
        typeColumn.getColumn().setText("Element Type");
        typeColumn.setLabelProvider(new ColumnLabelProvider() {
            @Override
            public String getText(Object element) {
                return ((LabelEntry) element).typeName;
            }
        });

        TableViewerColumn labelColumn = new TableViewerColumn(viewer, SWT.NONE);
        labelColumn.getColumn().setWidth(480);
        labelColumn.getColumn().setText("Default Label");
        labelColumn.setLabelProvider(new ColumnLabelProvider() {
            @Override
            public String getText(Object element) {
                return escape(((LabelEntry) element).label);
            }
        });

        labelColumn.setEditingSupport(new EditingSupport(viewer) {
            @Override
            protected boolean canEdit(Object element) {
                return true;
            }

            @Override
            protected CellEditor getCellEditor(Object element) {
                return new TextCellEditor(viewer.getTable());
            }

            @Override
            protected Object getValue(Object element) {
                return escape(((LabelEntry) element).label);
            }

            @Override
            protected void setValue(Object element, Object value) {
                ((LabelEntry) element).label = unescape(value.toString());
                viewer.update(element, null);
            }
        });

        viewer.setContentProvider(ArrayContentProvider.getInstance());
        viewer.setInput(entries);
    }

    /** Puts the same label on every row. Like any other edit, this can still be cancelled. */
    private void applyToAllTypes() {
        String label = unescape(allTypesText.getText());
        if (label.isEmpty()) {
            return;
        }
        viewer.applyEditorValue();
        for (LabelEntry entry : entries) {
            entry.label = label;
            entry.applied = true;
        }
        viewer.refresh();
    }

    @Override
    protected void okPressed() {
        viewer.applyEditorValue();

        Map<Class<?>, String> changes = new LinkedHashMap<>();
        for (LabelEntry entry : entries) {
            // A label applied to all types counts even if it was already the default, so that existing elements can get it
            if (entry.applied || !entry.label.equals(labelManager.getDefaultLabel(entry.type))) {
                changes.put(entry.type, entry.label);
            }
        }

        if (changes.isEmpty()) {
            super.okPressed();
            return;
        }

        LabelUpdate update = new LabelUpdate(IEditorModelManager.INSTANCE.getModels(), changes, labelManager);
        int standardCount = update.getStandardCount();
        int customCount = update.getCustomCount();
        boolean updateExisting = false;
        boolean includeCustom = false;

        if (standardCount + customCount > 0) {
            String message = "Your default labels will be saved. Do you also want to update existing elements "
                    + "of these types, in all open models?\n\n"
                    + "Elements without a custom label: " + standardCount + "\n"
                    + "Elements with a custom label: " + customCount + "\n\n"
                    + "You can undo the update with Edit > Undo in each model.";
            int answer;
            if (customCount > 0) {
                MessageDialogWithToggle dialog = MessageDialogWithToggle.openYesNoCancelQuestion(getShell(),
                        "Update Existing Elements?", message, "Also replace custom labels", false, null, null);
                answer = dialog.getReturnCode();
                includeCustom = dialog.getToggleState();
            }
            else {
                int button = new MessageDialog(getShell(), "Update Existing Elements?", null, message, MessageDialog.QUESTION, 0,
                        IDialogConstants.YES_LABEL, IDialogConstants.NO_LABEL, IDialogConstants.CANCEL_LABEL).open();
                answer = button == 0 ? IDialogConstants.YES_ID : button == 1 ? IDialogConstants.NO_ID : IDialogConstants.CANCEL_ID;
            }

            if (answer != IDialogConstants.YES_ID && answer != IDialogConstants.NO_ID) {
                return; // Back to the list of labels
            }
            updateExisting = answer == IDialogConstants.YES_ID;
        }

        try {
            labelManager.setDefaultLabels(changes);
        }
        catch (IOException ex) {
            MessageDialog.openError(getShell(), "Manage Default Labels", "The default labels could not be saved:\n" + ex.getMessage());
            return;
        }

        if (updateExisting) {
            update.execute(includeCustom);
        }

        super.okPressed();
    }

    /** Shows line breaks as \n, because the label is edited on one line */
    private static String escape(String label) {
        return label.replace("\n", "\\n");
    }

    private static String unescape(String text) {
        return LabelManager.normalize(text.replace("\\n", "\n"));
    }

    private static class LabelEntry {
        private final Class<?> type;
        private final String typeName;
        private String label;
        private boolean applied;

        LabelEntry(Class<?> type, String label) {
            this.type = type;
            this.typeName = LabelManager.getFriendlyClassName(type);
            this.label = label;
        }
    }
}
