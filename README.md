# Archi Default Label Plugin

[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Archi](https://img.shields.io/badge/Archi-5.6+-green.svg)](https://www.archimatetool.com/)
[![Java](https://img.shields.io/badge/Java-21+-orange.svg)](https://www.oracle.com/java/)

An Archi plugin that automatically applies configurable label expressions to ArchiMate elements when they are created in diagrams.

> **Thank you to the original author**
>
> This is a fork of [archi-auto-label-config](https://github.com/titorecbr/archi-auto-label-config), created by **Victor Carvalho** (VH System). Many thanks to Victor for designing and building this plugin, and for sharing it with the Archi community under the MIT License. This fork builds on that work with support for Archi 5.12.1, one label for all element types, and safer bulk updates.

## 🎯 Purpose

When working with large ArchiMate models in Archi, you often want elements to display specific information using label expressions (like `${name}`, `${type}`, or `${specialization}`). Normally, you have to manually set these expressions for each element after creation.

**This plugin automates that process** by allowing you to configure default label expressions for each ArchiMate element type. When you create a new element in a diagram, the plugin automatically applies the appropriate label expression based on the element type.

## ✨ Features

- **🔄 Automatic Label Application**: Automatically applies pre-configured label expressions when new elements are added to diagrams
- **⚡ Bulk Update**: Update existing elements when you change label configurations, with undo, keeping custom labels by default
- **🧩 Same Label for All Types**: Apply one label to every element type at once
- **⚙️ Configurable per Element Type**: Set a different default label for every ArchiMate element type
- **🎨 User-Friendly Interface**: Easy-to-use dialog for managing default labels with inline editing
- **💾 Persistent Configuration**: Settings are automatically saved and persist between Archi sessions

## 📦 Installation

### Option 1: Quick Install (Recommended)

1. Download the latest release: `com.vhsystem.defaultlabel_1.0.2.jar`
2. Copy the file to Archi's dropins folder:
   - **Linux/Mac**: `~/.archi/dropins/`
   - **Windows**: `%APPDATA%\Archi\dropins\`
3. Restart Archi
4. Verify the plugin is installed by checking **Tools → Manage Default Labels**

### Option 2: Build from Source

```bash
# Clone the repository
git clone <repository-url>
cd archi-auto-label-config

# Build the plugin (requires Archi installation)
bash scripts/build_final.sh /path/to/archi

# Install
cp -r final-plugin/com.vhsystem.defaultlabel_1.0.2 ~/.archi/dropins/

# Restart Archi
```

## 🚀 Usage

### Configuring Default Labels

1. Open Archi
2. Go to **Tools → Manage Default Labels**
3. A dialog displays all ArchiMate element types with their current default labels
4. **Double-click** any "Default Label" cell to edit
5. Enter your label expression using Archi's syntax
6. Use `\n` for a new line, or leave the cell empty for no default label
7. Click **OK** to save, or **Cancel** to discard your changes

To use one label for every type, enter it at the top of the dialog and click **Apply to All Types**.

### Visual Guide

The **Manage Default Labels** dialog lets you set the default label for each ArchiMate element type, or one label for all of them:

![Manage Default Labels Dialog](docs/images/manage-labels-dialog.png)

**What's in the dialog:**
- **Same label for all types**: Enter a label here and click **Apply to All Types** to put it on every row. The box starts with the plugin's built-in label. You can still edit individual rows afterwards
- **Element Type column**: Lists every ArchiMate element type alphabetically
- **Default Label column**: Shows the label for each type. Double-click a cell to edit it, use `\n` for a new line, or leave it empty for no default label
- **OK**: Saves your labels, so they apply to new elements and are kept between Archi sessions. If existing elements are affected, the plugin asks whether to update them too (see [Bulk Update Feature](#bulk-update-feature))
- **Cancel**: Closes the dialog without saving anything

In the example above, every type has the same label:

```
${if:${specialization}:<<${specialization}>>\n}${property:ID}\n${name}
```

It has three parts:
- `${if:${specialization}:<<${specialization}>>\n}` shows the specialization on its own line, and nothing if the element has no specialization
- `${property:ID}\n` shows the element's `ID` property on the next line
- `${name}` shows the element's name

### Supported Label Expression Variables

The plugin supports all of Archi's label expression variables:

| Variable | Description | Example |
|----------|-------------|---------|
| `${name}` | Element name | "Customer Service" |
| `${type}` | Element type | "BusinessProcess" |
| `${specialization}` | Element specialization | "Critical Process" |
| `${documentation}` | Element documentation | First line of docs |
| `${property:key}` | Custom property value | `${property:Status}` |

### Example Configurations

**Display name and type:**
```
${name} (${type})
```

**Display specialization when available:**
```
${name}${if:${specialization}: (${specialization})}
```

**Show custom property:**
```
${name} - ${property:Status}
```

### How It Works

1. You configure default labels for element types (e.g., BusinessActor → `${name}`)
2. When you drag a BusinessActor onto a diagram, the plugin detects the creation
3. The plugin automatically sets the element's label expression to `${name}`
4. The element immediately displays according to your configured expression

### Bulk Update Feature

When you change default labels and click **OK**, the plugin offers to update existing elements in all open models:

- **Yes** saves your labels and updates existing elements of the types you changed
- **No** saves your labels for new elements only
- **Cancel** goes back to the list

Custom labels are kept unless you tick **Also replace custom labels**. Each model is updated in one step that you can undo with **Edit → Undo**.

See [docs/BULK_UPDATE_FEATURE.md](docs/BULK_UPDATE_FEATURE.md) for complete documentation.

## 🏗️ Supported ArchiMate Elements

The plugin supports every element type in your version of Archi. In Archi 5.12.1 there are 61, across all layers:

- **Strategy**: Resource, Capability, Course of Action, Value Stream
- **Business**: Business Actor, Business Role, Business Process, Business Service, etc.
- **Application**: Application Component, Application Function, Application Service, etc.
- **Technology and Physical**: Node, Device, System Software, Equipment, Facility, etc.
- **Motivation**: Stakeholder, Driver, Goal, Outcome, Principle, Requirement, etc.
- **Implementation & Migration**: Work Package, Deliverable, Plateau, Gap, etc.
- **Other**: Location, Grouping, Junction

## 🔧 Technical Details

### Architecture

- **Plugin Type**: Eclipse/OSGi plugin for Archi
- **Activation**: Uses `org.eclipse.ui.startup` extension point for early initialization
- **Event Handling**: Listens to `IEditorModelManager.PROPERTY_ECORE_EVENT` for element creation
- **Storage**: `default_labels.properties` in the plugin's state folder

### Key Components

```
src/com/vhsystem/defaultlabel/
├── DefaultLabelPlugin.java        # Main plugin activator
├── LabelManager.java              # Default labels, applied to new elements
├── LabelUpdate.java               # Undoable update of existing elements
├── StartupHandler.java            # Early startup initialization
├── dialogs/
│   └── ManageLabelsDialog.java    # Configuration UI
└── handlers/
    └── ManageLabelsHandler.java   # Menu command handler
```

### Requirements

- **Archi**: Version 5.6 or later
- **Java**: Version 21 or later
- **OSGi**: Compatible with Eclipse OSGi framework

## 🛠️ Development

### Project Structure

```
archi-auto-label-config/
├── src/                          # Source code
├── scripts/
│   ├── build_final.sh           # Build script
│   └── ...
├── final-plugin/                # Compiled plugin output
├── META-INF/
│   └── MANIFEST.MF              # OSGi manifest
├── plugin.xml                   # Plugin extension points
└── README.md                    # This file
```

### Building

```bash
# Build the plugin
bash scripts/build_final.sh /path/to/archi

# Output will be in: final-plugin/com.vhsystem.defaultlabel_1.0.2/
```

### Debugging

Errors are written to Archi's log. On Windows: `%APPDATA%\Archi\.metadata\.log`

## 📝 Configuration Files

### Default Labels Storage

Labels are stored in `default_labels.properties`, in the plugin's folder inside Archi's data folder. On Windows:

`%APPDATA%\Archi\.metadata\.plugins\com.vhsystem.defaultlabel\default_labels.properties`

### Menu Integration

The plugin adds a menu item to Archi's Tools menu using the standard Eclipse menu ID:

```xml
<menuContribution locationURI="menu:tools?after=additions">
  <command label="Manage Default Labels" .../>
</menuContribution>
```

## 🐛 Troubleshooting

### Plugin not appearing in Tools menu

1. Verify the plugin file is in the dropins folder
2. Restart Archi completely
3. Check console output for errors:
   ```bash
   /path/to/Archi/Archi -consoleLog
   ```

### Labels not being applied automatically

1. Open **Tools → Manage Default Labels** to trigger initialization
2. Check that you've configured a label for the element type
3. Verify the element is being added to a **diagram** (not just the model tree)

### Plugin not loading on startup

1. Clear OSGi cache:
   ```bash
   rm -rf ~/.archi/config/org.eclipse.osgi/*
   ```
2. Restart Archi

### Still having issues?

Look for `com.vhsystem.defaultlabel` in Archi's log (on Windows, `%APPDATA%\Archi\.metadata\.log`).

## 🤝 Contributing

Contributions are welcome! Please feel free to submit pull requests or open issues for bugs and feature requests.

### Development Setup

1. Clone the repository
2. Import into Eclipse IDE with PDE (Plugin Development Environment)
3. Set target platform to your Archi installation
4. Make your changes
5. Test with `bash scripts/build_final.sh`
6. Submit a pull request

See [docs/CONTRIBUTING.md](docs/CONTRIBUTING.md) for detailed contribution guidelines.

## 📄 License

This project is licensed under the MIT License - see the [docs/LICENSE](docs/LICENSE) file for details.

## 👤 Author

**VH System**

## 🙏 Acknowledgments

- Built for [Archi - ArchiMate Modelling Tool](https://www.archimatetool.com/)
- Uses the [ArchiMate® 3.x specification](https://www.opengroup.org/archimate-forum/archimate-overview)

## 📚 Additional Documentation

### User Guides
- [docs/QUICK_START.md](docs/QUICK_START.md) - Get started in 5 minutes
- [docs/INSTALL.md](docs/INSTALL.md) - Complete installation guide
- [docs/BULK_UPDATE_FEATURE.md](docs/BULK_UPDATE_FEATURE.md) - Bulk update documentation

### Developer Guides
- [docs/BUILD_GUIDE.md](docs/BUILD_GUIDE.md) - Build from source instructions
- [docs/FIND_DEPENDENCIES.md](docs/FIND_DEPENDENCIES.md) - Locating Archi dependencies
- [docs/CONTRIBUTING.md](docs/CONTRIBUTING.md) - Contribution guidelines
- [docs/DISTRIBUTION_GUIDE.md](docs/DISTRIBUTION_GUIDE.md) - Distribution instructions

### Project Documentation
- [docs/CHANGELOG.md](docs/CHANGELOG.md) - Version history and changelog
- [docs/PROJECT_SUMMARY.md](docs/PROJECT_SUMMARY.md) - Complete project overview
- [docs/LICENSE](docs/LICENSE) - MIT License
- [docs/EXPORT_INSTRUCTIONS.txt](docs/EXPORT_INSTRUCTIONS.txt) - Eclipse export procedures

## 🔄 Version History

### Version 1.0.2
- Same label for all types
- Bulk updates keep custom labels by default and can be undone
- Fixes for labels lost, reset or restored unexpectedly

### Version 1.0.1
- Fixed the plugin failing to load in Archi 5.12.1

See [docs/CHANGELOG.md](docs/CHANGELOG.md) for details.

### Version 1.0.0
- ✨ Initial release
- ✅ Support for all 73 ArchiMate 3.x element types
- ✅ Automatic label application on element creation
- ✅ **Bulk update feature** for existing elements
- ✅ User-friendly configuration dialog with inline editing
- ✅ Persistent settings with preferences API
- ✅ Integration with Tools menu
- ✅ Multi-model workspace support
---
**Made with ❤️ for the Archi community**