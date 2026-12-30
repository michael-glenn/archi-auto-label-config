package com.vhsystem.defaultlabel;

import org.eclipse.ui.IStartup;

/**
 * Loading this class at startup activates the plugin, which registers the model listener.
 */
public class StartupHandler implements IStartup {

    @Override
    public void earlyStartup() {
        // Nothing to do: activation happens in DefaultLabelPlugin.start()
    }
}
