
package com.retroeditor.controller.projectExplorer;

import com.retroeditor.service.AppLogger;
import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.Optional;
import java.util.ResourceBundle;

import com.retroeditor.controller.MainController;
import com.retroeditor.model.ProjectExplorerModel;
import com.retroeditor.util.FileTypeIcons;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.TreeCell;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;


public class ProjectExplorerController {
    
    ProjectExplorerModel projectExplorerModel = new ProjectExplorerModel();

    // Subclase para asociar File a cada TreeItem
    private static class FileTreeItem extends javafx.scene.control.TreeItem<String> {

        private final File file;

        public FileTreeItem(File file) {
            super(file != null ? file.getName() : "");
            this.file = file;
        }

        public File getFile() { return file; }
    }


    @FXML
    private TreeView<String> treeView;
    private File             rootDirectory;
    private MainController   mainController;
    private ResourceBundle   bundle;

    /**
     * Establece el controlador principal para permitir la comunicación.
     * @param mainController Controlador principal.
     */
    public void setMainController(MainController mainController) {
        this.mainController = mainController;
    }

    /**
     * Idioma de los menús y diálogos del explorador. Si el árbol ya está montado, se
     * recrean sus celdas para que el menú contextual salga en el idioma nuevo.
     */
    public void setBundle(ResourceBundle bundle) {
        this.bundle = bundle;
        if (treeView != null && treeView.getCellFactory() != null) {
            var factory = treeView.getCellFactory();
            treeView.setCellFactory(null);
            treeView.setCellFactory(factory);
        }
    }

    private String msg(String key, String fallback) {
        if (bundle == null || !bundle.containsKey(key)) return fallback;
        return bundle.getString(key);
    }

    private String msgFmt(String key, String fallback, Object... args) {
        return MessageFormat.format(msg(key, fallback), args);
    }

    /**
     * Establece el directorio raíz para el explorador de proyectos.
     * @param dir Directorio raíz.
     */
    public void setRootDirectory(File dir) {
        this.rootDirectory = dir;
        FileTreeItem rootItem = createNode(dir);

        if (rootItem != null) {
            treeView.setRoot(rootItem);
            rootItem.setExpanded(true);
        } else {
            treeView.setRoot(null);
        }

        treeView.setShowRoot(true);

        treeView.setCellFactory(param -> new TreeCell<String>() {

            private final ContextMenu cellMenu = new ContextMenu();
            private final MenuItem newFileItem = new MenuItem(msg("explorer.menu.newFile", "Nuevo archivo"));
            private final MenuItem newFolderItem = new MenuItem(msg("explorer.menu.newFolder", "Nueva carpeta"));
            private final MenuItem renameItem = new MenuItem(msg("explorer.menu.rename", "Renombrar"));
            private final MenuItem deleteItem = new MenuItem(msg("explorer.menu.delete", "Eliminar"));
            private final MenuItem openInSplitItem = new MenuItem(msg("explorer.menu.openInSplit", "Abrir en vista dividida"));
            private final MenuItem runRomItem = new MenuItem(msg("explorer.menu.runRom", "Ejecutar ROM en emulador"));
            private final MenuItem openInExplorerItem = new MenuItem(msg("explorer.menu.openInExplorer", "Abrir directorio en Windows"));

            // Submenú Git (visible solo sobre la raíz del proyecto)
            private final Menu gitMenu = new Menu(msg("menu.git", "Git"));
            private final MenuItem gitPanelItem = new MenuItem(msg("git.status.openPanel", "Abrir panel Git"));
            private final MenuItem gitCommitItem = new MenuItem(msg("explorer.git.commit", "Commit..."));
            private final MenuItem gitPullItem = new MenuItem(msg("git.panel.pull", "Pull"));
            private final MenuItem gitPushItem = new MenuItem(msg("git.panel.push", "Push"));
            private final MenuItem gitBranchItem = new MenuItem(msg("explorer.git.newBranch", "Nueva rama..."));
            private final MenuItem gitStashItem = new MenuItem(msg("git.panel.stash", "Stash"));
            private final MenuItem gitStashPopItem = new MenuItem(msg("git.panel.stash.pop", "Recuperar stash"));
            private final MenuItem gitShareItem = new MenuItem(msg("menu.git.share", "Publicar en GitHub..."));
            private final MenuItem gitReleaseItem = new MenuItem(msg("menu.git.release", "Publicar release..."));
            private final MenuItem gitIssuesItem = new MenuItem(msg("menu.git.issues", "Issues..."));

            {
                cellMenu.getItems().addAll(newFileItem, newFolderItem, renameItem, deleteItem, openInSplitItem, runRomItem, openInExplorerItem);

                gitMenu.getItems().addAll(
                    gitPanelItem, new SeparatorMenuItem(),
                    gitCommitItem, gitPullItem, gitPushItem, new SeparatorMenuItem(),
                    gitBranchItem, gitStashItem, gitStashPopItem, new SeparatorMenuItem(),
                    gitShareItem, gitReleaseItem, gitIssuesItem);
                cellMenu.getItems().addAll(gitMenu);

                gitPanelItem.setOnAction(e -> {
                    if (mainController != null) mainController.openGitPanel();
                });

                gitCommitItem.setOnAction(e -> {
                    if (mainController == null) return;
                    TextInputDialog dialog = new TextInputDialog();
                    dialog.setTitle(msg("explorer.git.commit.title", "Commit"));
                    dialog.setHeaderText(msg("explorer.git.commit.header", "Commit de todos los cambios del proyecto"));
                    dialog.setContentText(msg("explorer.git.commit.label", "Mensaje del commit:"));
                    dialog.showAndWait().ifPresent(message -> {
                        if (message != null && !message.trim().isEmpty()) {
                            mainController.gitCommit(message.trim());
                        }
                    });
                });

                gitPullItem.setOnAction(e -> {
                    if (mainController != null) mainController.gitPull();
                });

                gitPushItem.setOnAction(e -> {
                    if (mainController != null) mainController.gitPush();
                });

                gitBranchItem.setOnAction(e -> {
                    if (mainController != null) mainController.gitNewBranch();
                });

                gitStashItem.setOnAction(e -> {
                    if (mainController != null) mainController.gitStash();
                });

                gitStashPopItem.setOnAction(e -> {
                    if (mainController != null) mainController.gitStashPop();
                });

                gitShareItem.setOnAction(e -> {
                    if (mainController != null) mainController.shareToGithub();
                });

                gitReleaseItem.setOnAction(e -> {
                    if (mainController != null) mainController.publishRelease();
                });

                gitIssuesItem.setOnAction(e -> {
                    if (mainController != null) mainController.showIssues();
                });

                openInSplitItem.setOnAction(e -> {
                    FileTreeItem selected = (FileTreeItem) getTreeItem();
                    File file = getFileFromTreeItem(selected);
                    if (file != null && file.isFile() && mainController != null) {
                        mainController.openFileInSecondaryTab(file);
                    }
                });

                newFileItem.setOnAction(e -> {

                    FileTreeItem selected = (FileTreeItem) getTreeItem();
                    File         parent0  = getFileFromTreeItem(selected);

                    final File parent = (parent0 == null) ? rootDirectory : parent0;

                    if (parent != null && parent.isDirectory()) {
                        TextInputDialog dialog = new TextInputDialog(msg("explorer.newFile.defaultName", "nuevo.c"));
                        dialog.setTitle(msg("explorer.newFile.title", "Nuevo archivo"));
                        dialog.setHeaderText(msgFmt("explorer.newFile.header", "Crear nuevo archivo en {0}", parent.getName()));
                        dialog.setContentText(msg("explorer.newFile.label", "Nombre del archivo:"));

                        dialog.showAndWait().ifPresent(rawName -> {
                            String name = rawName != null ? rawName.trim() : "";

                            if (name.isEmpty()) {
                                showError(msg("explorer.name.invalid", "Nombre inválido."));
                                return;
                            }

                            if (name.contains(java.io.File.separator) || name.contains("/")) {
                                showError(msg("explorer.name.separator", "El nombre no puede contener separadores de ruta."));
                                return;
                            }

                            System.out.println("[ProjectExplorer] Creating file '" + name + "' in " + parent.getAbsolutePath());
                            
                            try {
                                java.io.File created = new File(parent, name);
                                projectExplorerModel.createFile(parent, name);
                                refreshTree();

                                javafx.application.Platform.runLater(() -> {
                                    // seleccionar el nuevo archivo en el árbol
                                    expandAndSelect(created);

                                    // abrir el archivo en el editor
                                    if (mainController != null) {
                                        mainController.openFileFromExplorer(created);
                                    }

                                    javafx.scene.control.Alert ok = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                                    
                                    ok.setTitle      (msg("explorer.newFile.created.title", "Archivo creado"));
                                    ok.setHeaderText (null);
                                    ok.setContentText(msgFmt("explorer.newFile.created.content", "Archivo creado: {0}", name));
                                    ok.showAndWait   ();
                                });

                            } catch (IOException ex) {
                                AppLogger.error("ProjectExplorerController", "Error al crear el archivo " + name, ex);
                                showError(msgFmt("explorer.newFile.error", "Error al crear archivo: {0}", String.valueOf(ex.getMessage())));
                            }
                        });
                    }
                });

                // Acción para crear nueva carpeta
                newFolderItem.setOnAction(e -> {
                    FileTreeItem selected = (FileTreeItem) getTreeItem();
                    File         parent0  = getFileFromTreeItem(selected);

                    final File parent = (parent0 == null) ? rootDirectory : parent0;
                    
                    if (parent != null && parent.isDirectory()) {
                        TextInputDialog dialog = new TextInputDialog(msg("explorer.newFolder.defaultName", "nueva_carpeta"));

                        dialog.setTitle(msg("explorer.newFolder.title", "Nueva carpeta"));
                        dialog.setHeaderText(msgFmt("explorer.newFolder.header", "Crear nueva carpeta en {0}", parent.getName()));
                        dialog.setContentText(msg("explorer.newFolder.label", "Nombre de la carpeta:"));

                        dialog.showAndWait().ifPresent(rawName -> {
                            String name = rawName != null ? rawName.trim() : "";

                            if (name.isEmpty()) {
                                showError(msg("explorer.name.invalid", "Nombre inválido."));
                                return;
                            }

                            if (name.contains(java.io.File.separator) || name.contains("/")) {
                                showError(msg("explorer.name.separator", "El nombre no puede contener separadores de ruta."));
                                return;
                            }

                            System.out.println("[ProjectExplorer] Creating directory '" + name + "' in " + parent.getAbsolutePath());
                            
                            try {
                                java.io.File createdDir = new File(parent, name);
                                projectExplorerModel.createDirectory(parent, name);
                                refreshTree();
                                javafx.application.Platform.runLater(() -> {
                                    
                                    // expandir y seleccionar la nueva carpeta en el árbol
                                    expandAndSelect(createdDir);
                                    
                                    // Asegurar que la carpeta creada esté expandida para que el usuario pueda crear archivos dentro
                                    FileTreeItem found = findTreeItem((FileTreeItem) treeView.getRoot(), createdDir);
                                    
                                    if (found != null) found.setExpanded(true);

                                    javafx.scene.control.Alert ok = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION);
                                    
                                    ok.setTitle      (msg("explorer.newFolder.created.title", "Carpeta creada"));
                                    ok.setHeaderText (null);
                                    ok.setContentText(msgFmt("explorer.newFolder.created.content", "Carpeta creada: {0}", name));
                                    ok.showAndWait   ();
                                });

                            } catch (IOException ex) {
                                AppLogger.error("ProjectExplorerController", "Error al crear la carpeta " + name, ex);
                                showError(msgFmt("explorer.newFolder.error", "Error al crear carpeta: {0}", String.valueOf(ex.getMessage())));
                            }
                        });
                    }
                });

                openInExplorerItem.setOnAction(e -> {
                    FileTreeItem selected = (FileTreeItem) getTreeItem();
                    File target = getFileFromTreeItem(selected);
                    openDirectoryInWindowsExplorer(target);
                });

                runRomItem.setOnAction(e -> {
                    FileTreeItem selected = (FileTreeItem) getTreeItem();
                    File target = getFileFromTreeItem(selected);

                    if (target == null || !target.isFile()) {
                        showError(msg("explorer.runRom.selectFile", "Selecciona un archivo ROM para ejecutar."));
                        return;
                    }

                    if (mainController == null) {
                        showError(msg("explorer.runRom.unavailable", "No hay controlador principal disponible para ejecutar la ROM."));
                        return;
                    }

                    mainController.runRomFromProjectExplorer(target);
                });

                renameItem.setOnAction(e -> {
                    FileTreeItem selected = (FileTreeItem) getTreeItem();
                    renameTreeItem(selected);
                });

                deleteItem.setOnAction(e -> {
                    FileTreeItem selected = (FileTreeItem) getTreeItem();
                    deleteTreeItem(selected);
                });

                // Manejo de clic derecho para seleccionar el ítem
                this.setOnMousePressed(evt -> {

                    if (evt.isSecondaryButtonDown()) {

                        FileTreeItem ti = (FileTreeItem) getTreeItem();

                        if (ti != null) {
                            treeView.getSelectionModel().select(ti);
                        }
                    }
                });
                
                // Mostrar el menú contextual en la ubicación del puntero para garantizar la visibilidad
                this.setOnContextMenuRequested(evt -> {
                    
                    try {
                        FileTreeItem ti = (FileTreeItem) getTreeItem();
                        cellMenu.show(this, evt.getScreenX(), evt.getScreenY());
                        evt.consume();
                    } catch (Exception ex) {
                        AppLogger.error("ProjectExplorerController", "Error al mostrar el menú contextual", ex);
                    }
                });
            }

            /**
             * Actualiza el contenido de la celda.
             * @param String  item
             * @param boolean empty
             */
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    setContextMenu(null);
                } else {
                    FileTreeItem treeItem = (FileTreeItem) getTreeItem();
                    File file = null;

                    if (treeItem != null) file = treeItem.getFile();

                    if (file == null && treeItem != null && treeItem.getParent() == null) file = rootDirectory;

                    javafx.scene.Node iconNode;

                    if (file != null && file.isDirectory()) {
                        iconNode = FileTypeIcons.iconForDirectory();
                    } else {
                        iconNode = FileTypeIcons.iconForFile(file);
                    }
                    
                    javafx.scene.layout.HBox hbox = new javafx.scene.layout.HBox(5, iconNode, new javafx.scene.control.Label(item));
                    setGraphic(hbox);
                    setText(null);
                    boolean canRunRom = file != null
                        && file.isFile()
                        && mainController != null
                        && mainController.isSupportedRomFile(file);
                    boolean canDelete = file != null
                        && !(rootDirectory != null && file.getAbsolutePath().equals(rootDirectory.getAbsolutePath()));
                    boolean canRename = canDelete;
                    boolean isRoot = rootDirectory != null
                        && file != null
                        && file.getAbsolutePath().equals(rootDirectory.getAbsolutePath());
                    runRomItem.setDisable(!canRunRom);
                    renameItem.setDisable(!canRename);
                    deleteItem.setDisable(!canDelete);
                    gitMenu.setVisible(isRoot);
                    // Asignar el menú contextual a la celda para que la acción use el TreeItem de esta celda
                    setContextMenu(cellMenu);
                }
            }
        });

        // Permitir abrir archivo con Enter
        treeView.setOnKeyPressed((KeyEvent event) -> {

            if (event.getCode() == KeyCode.ENTER) {
                FileTreeItem selected = (FileTreeItem) treeView.getSelectionModel().getSelectedItem();

                if (selected != null) {
                    File file = getFileFromTreeItem(selected);

                    if (file != null && file.isFile() && mainController != null) {
                        mainController.openFileFromExplorer(file);
                    }
                }
                event.consume();
                return;
            }

            if (event.getCode() == KeyCode.DELETE) {
                FileTreeItem selected = (FileTreeItem) treeView.getSelectionModel().getSelectedItem();

                deleteTreeItem(selected);

                event.consume();
            }
        });

        // Doble click para abrir archivo
        treeView.setOnMouseClicked((MouseEvent event) -> {

            if (event.getClickCount() == 2) {
                FileTreeItem selected = (FileTreeItem) treeView.getSelectionModel().getSelectedItem();

                if (selected != null) {
                    File file = getFileFromTreeItem(selected);

                    if (file != null && file.isFile() && mainController != null) {
                        if (mainController.isSupportedRomFile(file)) {
                            mainController.runRomFromProjectExplorer(file);
                        } else {
                            mainController.openFileFromExplorer(file);
                        }
                    }
                }
            }
        });
    }

    // Recursivo: crea el árbol de archivos y carpetas
    private FileTreeItem createNode(File file) {

        if (file == null) return null;

        FileTreeItem node = new FileTreeItem(file);

        if (file.isDirectory()) {
            // añadir un nodo hijo ficticio para mostrar el icono de expansión
            node.getChildren().add(new javafx.scene.control.TreeItem<>(""));

            // cuando se expanda, cargar los hijos reales
            node.addEventHandler(javafx.scene.control.TreeItem.branchExpandedEvent(), ev -> {
                javafx.scene.control.TreeItem<?> sourceItem = (javafx.scene.control.TreeItem<?>) ev.getSource();

                if (!(sourceItem instanceof FileTreeItem)) return;

                FileTreeItem source = (FileTreeItem) sourceItem;

                // Si solo tiene el nodo ficticio, cargar los hijos reales
                if (source.getChildren().size() == 1 && !(source.getChildren().get(0) instanceof FileTreeItem)) {
                    source.getChildren().clear();
                    File f = source.getFile();

                    if (f != null && f.isDirectory()) {
                        File[] files = f.listFiles();

                        if (files != null) {
                            java.util.Arrays.sort(files, (a, b) -> {

                                if (a.isDirectory() && !b.isDirectory()) return -1;

                                if (!a.isDirectory() && b.isDirectory()) return 1;

                                return a.getName().compareToIgnoreCase(b.getName());
                            });
                            for (File child : files) {
                                FileTreeItem childNode = createNode(child);

                                if (childNode != null) source.getChildren().add(childNode);
                            }
                        }
                    }
                }
            });
        }
        return node;
    }

    /**
     * Refresca el árbol de archivos.
     */
    public void refreshTree() {
        if (rootDirectory != null) setRootDirectory(rootDirectory);
    }

    @FXML
    private void onRefreshTree() {
        refreshTree();
    }

    /**
     * Encuentra un FileTreeItem buscando por la ruta absoluta del archivo.
     * @param root   Nodo raíz donde iniciar la búsqueda.
     * @param target Archivo a buscar.
     * @return FileTreeItem correspondiente al archivo, o null si no se encuentra.
     */
    private FileTreeItem findTreeItem(FileTreeItem root, File target) {
        if (root == null || target == null) return null;

        File f = root.getFile();

        if (f != null && f.getAbsolutePath().equals(target.getAbsolutePath())) return root;

        for (javafx.scene.control.TreeItem<String> child : root.getChildren()) {
            if (child instanceof FileTreeItem) {
                FileTreeItem found = findTreeItem((FileTreeItem) child, target);

                if (found != null) return found;
            }
        }
        return null;
    }

    /**
     * Expande y selecciona un archivo o carpeta en el árbol.
     * @param File target Archivo o carpeta a seleccionar.
     */
    private void expandAndSelect(File target) {

        if (target == null || treeView == null) return;

        FileTreeItem root = (FileTreeItem) treeView.getRoot();

        if (root == null) return;

        FileTreeItem found = findTreeItem(root, target);

        if (found == null) return;

        // expande los padres
        javafx.scene.control.TreeItem<String> parent = found.getParent();

        while (parent != null) {
            parent.setExpanded(true);
            parent = parent.getParent();
        }
        
        // selecciona y desplaza
        treeView.getSelectionModel().select(found);
        treeView.scrollTo(treeView.getSelectionModel().getSelectedIndex());
    }

    /**
     * Selecciona en el árbol el archivo abierto en una pestaña, expandiendo
     * los directorios intermedios (el árbol carga sus hijos de forma diferida).
     */
    public void revealFile(File file) {
        if (file == null || treeView == null) return;
        FileTreeItem root = (FileTreeItem) treeView.getRoot();
        if (root == null || root.getFile() == null) return;

        Path rootPath = root.getFile().toPath().toAbsolutePath().normalize();
        Path target = file.toPath().toAbsolutePath().normalize();
        if (!target.startsWith(rootPath)) return;

        FileTreeItem current = root;
        current.setExpanded(true);
        for (Path segment : rootPath.relativize(target)) {
            FileTreeItem child = null;
            for (javafx.scene.control.TreeItem<String> candidate : current.getChildren()) {
                if (candidate instanceof FileTreeItem item && item.getFile() != null
                        && item.getFile().getName().equals(segment.toString())) {
                    child = item;
                    break;
                }
            }
            if (child == null) return;
            current = child;
            if (child.getFile().isDirectory()) child.setExpanded(true);
        }

        treeView.getSelectionModel().select(current);
        treeView.scrollTo(treeView.getSelectionModel().getSelectedIndex());
    }

    /**
     * Extrae el File asociado a un FileTreeItem.
     * @param FileTreeItem item
     * @return File
     */
    private File getFileFromTreeItem(FileTreeItem item) {

        if (item == null) return null;

        // Prefierir el File almacenado en el propio FileTreeItem
        File f = item.getFile();

        if (f != null) return f;

        // Si este es el nodo raíz (sin padre), usar rootDirectory como respaldo
        if (item.getParent() == null) return rootDirectory;

        return null;
    }

    /**
     * Muestra un mensaje de error.
     * @param String msg
     */
    private void showError(String msg) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(msg("alert.template.error.title", "Error"));
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    private boolean confirmDelete(File target) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle(msg("explorer.delete.title", "Confirmar borrado"));
        alert.setHeaderText(target.isDirectory()
            ? msgFmt("explorer.delete.header.folder", "Se va a borrar la carpeta: {0}", target.getName())
            : msgFmt("explorer.delete.header.file", "Se va a borrar el archivo: {0}", target.getName()));
        alert.setContentText(msg("explorer.delete.content", "Esta acción no se puede deshacer. ¿Quieres continuar?"));

        Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    private void deleteTreeItem(FileTreeItem selected) {
        if (selected == null) return;

        File target = getFileFromTreeItem(selected);
        if (target == null) return;

        if (rootDirectory != null && target.getAbsolutePath().equals(rootDirectory.getAbsolutePath())) {
            showError(msg("explorer.delete.root", "No se puede borrar la carpeta raíz del proyecto."));
            return;
        }

        if (!confirmDelete(target)) return;

        try {
            boolean targetWasDirectory = target.isDirectory();
            projectExplorerModel.deleteFileOrDirectory(target);
            if (mainController != null) {
                mainController.closeTabsForDeletedTarget(target, targetWasDirectory);
            }
            refreshTree();
        } catch (IOException ex) {
            showError(msgFmt("explorer.delete.error", "Error al borrar: {0}", String.valueOf(ex.getMessage())));
        }
    }

    public void renameSelectedTreeItem() {
        FileTreeItem selected = (FileTreeItem) treeView.getSelectionModel().getSelectedItem();
        renameTreeItem(selected);
    }

    private void renameTreeItem(FileTreeItem selected) {
        if (selected == null) {
            showError(msg("explorer.rename.select", "Selecciona un archivo o carpeta para renombrar."));
            return;
        }

        File target = getFileFromTreeItem(selected);
        if (target == null) {
            showError(msg("explorer.rename.unresolved", "No se pudo resolver el elemento seleccionado."));
            return;
        }

        if (rootDirectory != null && target.getAbsolutePath().equals(rootDirectory.getAbsolutePath())) {
            showError(msg("explorer.rename.root", "No se puede renombrar la carpeta raíz del proyecto."));
            return;
        }

        TextInputDialog dialog = new TextInputDialog(target.getName());
        dialog.setTitle(msg("explorer.rename.title", "Renombrar"));
        dialog.setHeaderText(target.isDirectory()
            ? msgFmt("explorer.rename.header.folder", "Renombrar carpeta: {0}", target.getName())
            : msgFmt("explorer.rename.header.file", "Renombrar archivo: {0}", target.getName()));
        dialog.setContentText(msg("explorer.rename.label", "Nuevo nombre:"));

        dialog.showAndWait().ifPresent(rawName -> {
            String newName = rawName != null ? rawName.trim() : "";

            if (newName.isEmpty()) {
                showError(msg("explorer.name.invalid", "Nombre inválido."));
                return;
            }

            if (newName.contains(java.io.File.separator) || newName.contains("/")) {
                showError(msg("explorer.name.separator", "El nombre no puede contener separadores de ruta."));
                return;
            }

            if (newName.equals(target.getName())) return;

            File renamedTarget = new File(target.getParentFile(), newName);

            try {
                projectExplorerModel.renameFileOrDirectory(target, newName);
                if (mainController != null) {
                    mainController.onProjectExplorerTargetRenamed(target, renamedTarget, target.isDirectory());
                }
                refreshTree();
                javafx.application.Platform.runLater(() -> expandAndSelect(renamedTarget));
            } catch (IOException ex) {
                showError(msgFmt("explorer.rename.error", "Error al renombrar: {0}", String.valueOf(ex.getMessage())));
            }
        });
    }

    private void openDirectoryInWindowsExplorer(File selectedPath) {
        File directoryToOpen = resolveDirectoryToOpen(selectedPath);

        if (directoryToOpen == null) {
            showError(msg("explorer.openDir.unresolved", "No se pudo resolver el directorio para abrir."));
            return;
        }

        if (!directoryToOpen.exists() || !directoryToOpen.isDirectory()) {
            showError(msgFmt("explorer.openDir.invalid", "El directorio no existe o no es válido: {0}", directoryToOpen.getAbsolutePath()));
            return;
        }

        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(directoryToOpen);
                return;
            }

            // Fallback específico para Windows si Desktop no está disponible.
            new ProcessBuilder("explorer.exe", directoryToOpen.getAbsolutePath()).start();
        } catch (IOException | SecurityException ex) {
            showError(msgFmt("explorer.openDir.error", "No se pudo abrir el directorio: {0}", String.valueOf(ex.getMessage())));
        }
    }

    private File resolveDirectoryToOpen(File selectedPath) {
        File target = selectedPath != null ? selectedPath : rootDirectory;

        if (target == null) return null;
        if (target.isDirectory()) return target;

        File parent = target.getParentFile();
        return parent != null ? parent : rootDirectory;
    }
}




