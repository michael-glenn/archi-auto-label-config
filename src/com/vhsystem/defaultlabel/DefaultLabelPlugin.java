package com.vhsystem.defaultlabel;

import org.eclipse.ui.plugin.AbstractUIPlugin;
import org.osgi.framework.BundleContext;

/**
 * Main plugin to manage default labels in Archi
 */
public class DefaultLabelPlugin extends AbstractUIPlugin {

    public static final String PLUGIN_ID = "com.vhsystem.defaultlabel";

    private static DefaultLabelPlugin plugin;

    private LabelManager labelManager;

    public static DefaultLabelPlugin getDefault() {
        return plugin;
    }

    @Override
    public void start(BundleContext context) throws Exception {
        super.start(context);
        plugin = this;
        labelManager = new LabelManager(getStateLocation().append("default_labels.properties").toFile());
        labelManager.registerModelListener();
    }

    public LabelManager getLabelManager() {
        return labelManager;
    }
}
