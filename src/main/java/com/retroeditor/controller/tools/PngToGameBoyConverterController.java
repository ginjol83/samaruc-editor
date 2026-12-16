package com.retroeditor.controller.tools;

import com.retroeditor.service.gameboy.GameBoyArrayFormatter;
import com.retroeditor.service.gameboy.GameBoyBitmapExportOptions;
import com.retroeditor.service.gameboy.GameBoyColorQuantizer;
import com.retroeditor.service.gameboy.GameBoyTilemapFormatter;
import com.retroeditor.service.gameboy.GameBoyTilemapResult;
import com.retroeditor.service.gameboy.PngToGameBoyBitmapConverter;
import com.retroeditor.service.gameboy.PngToGameBoyTilemapConverter;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.Node;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ResourceBundle;
import java.util.function.Consumer;

/**
 * Controlador para convertir PNG a código C en formato Game Boy 2bpp.
 * Soporta dos modos: Bitmap plano o Tilemap (para fondos con set_bkg_data/set_bkg_submap).
 *
 * Responsabilidades:
 * - Presentar dialog modal con opciones
 * - File picker para seleccionar PNG
 * - Preview simple de conversión
 * - Validaciones en tiempo real
 * - Export a file o clipboard
 */
public class PngToGameBoyConverterController {
    private static final String PREVIEW_WIDTH = "180";
    private static final String PREVIEW_HEIGHT = "144";

    private final PngToGameBoyBitmapConverter bitmapConverter = new PngToGameBoyBitmapConverter();
    private final PngToGameBoyTilemapConverter tilemapConverter = new PngToGameBoyTilemapConverter();
    private final GameBoyArrayFormatter formatter = new GameBoyArrayFormatter();
    private final GameBoyTilemapFormatter tilemapFormatter = new GameBoyTilemapFormatter();

    private File selectedPng;
    private byte[] convertedData;
    private GameBoyTilemapResult tilemapResult;
    private CheckBox chkCgbFlips;
    private Label lblTileCount;

    private Node rootNode;
    private Runnable closeHandler;
    private ResourceBundle bundle;

    /**
     * Crea la UI de la herramienta para mostrarla como pestaña del editor.
     */
    public Node createNode(File currentProjectDir, ResourceBundle bundle, Consumer<File> onExported) {
        this.bundle = bundle;
        return buildUi(currentProjectDir, bundle, onExported);
    }

    /**
     * Registra la acción a ejecutar cuando la pestaña de la herramienta se cierra.
     */
    public void setOnCloseRequest(Runnable onClose) {
        this.closeHandler = onClose;
    }

    private void requestClose() {
        if (closeHandler != null) {
            closeHandler.run();
        }
    }

    private Node buildUi(File currentProjectDir, ResourceBundle bundle, Consumer<File> onExported) {
        // === TOP: File selection ===
        Button btnSelectFile = new Button(msg(bundle, "tool.pngToGameBoy.selectFile", "Seleccionar PNG"));
        Label lblFileSelected = new Label("-");
        HBox fileBox = new HBox(10, btnSelectFile, lblFileSelected);
        fileBox.setAlignment(Pos.CENTER_LEFT);
        fileBox.setPadding(new Insets(10));

        // === CENTER: Options panel ===
        TextField txtArrayName = new TextField("bitmap_data");
        txtArrayName.setPrefWidth(200);

        ComboBox<String> comboExportMode = new ComboBox<>();
        // El modo se decide por la posición (0 = bitmap, 1 = tilemap), no por el texto traducido.
        comboExportMode.getItems().addAll(
            msg(bundle, "tool.pngToGameBoy.mode.bitmap", "Bitmap plano"),
            msg(bundle, "tool.pngToGameBoy.mode.tilemap", "Tilemap (para fondos GBDK)"));
        comboExportMode.getSelectionModel().selectFirst();
        comboExportMode.setPrefWidth(200);

        Spinner<Integer> spinWidth = new Spinner<>(8, 320, 160, 8);
        spinWidth.setPrefWidth(80);
        spinWidth.setDisable(true);

        Spinner<Integer> spinHeight = new Spinner<>(8, 256, 144, 8);
        spinHeight.setPrefWidth(80);
        spinHeight.setDisable(true);

        chkCgbFlips = new CheckBox(msg(bundle, "tool.pngToGameBoy.cgbFlips", "Reutilizar tiles espejados (Game Boy Color)"));
        chkCgbFlips.setTooltip(new Tooltip(msg(bundle, "tool.pngToGameBoy.cgbFlips.tooltip",
            "Un tile que es el espejo horizontal o vertical de otro usa el mismo, y el espejo va en un mapa de atributos (_map_attr). Solo la Game Boy Color puede espejar el fondo.")));
        lblTileCount = new Label();
        VBox tilemapOptions = new VBox(4, chkCgbFlips, lblTileCount);
        tilemapOptions.setVisible(false);
        tilemapOptions.setManaged(false);

        comboExportMode.valueProperty().addListener((obs, oldV, newV) -> {
            boolean isTilemap = comboExportMode.getItems().indexOf(newV) == 1;
            tilemapOptions.setVisible(isTilemap);
            tilemapOptions.setManaged(isTilemap);
            spinWidth.setDisable(isTilemap);
            spinHeight.setDisable(isTilemap);
            if (isTilemap) {
                spinWidth.getValueFactory().setValue(160);
                spinHeight.getValueFactory().setValue(144);
            }
        });

        Slider sliderContrast = new Slider(-50, 50, 0);
        sliderContrast.setPrefWidth(200);
        sliderContrast.setShowTickLabels(true);
        sliderContrast.setShowTickMarks(true);
        sliderContrast.setMajorTickUnit(10);
        sliderContrast.setMinorTickCount(1);
        Label lblContrastValue = new Label("0");
        sliderContrast.valueProperty().addListener((obs, oldV, newV) -> {
            lblContrastValue.setText(String.valueOf(newV.intValue()));
        });
        VBox contrastBox = new VBox(5,
            new HBox(10, sliderContrast, lblContrastValue)
        );

        CheckBox chkInvertColors = new CheckBox(msg(bundle, "tool.pngToGameBoy.invertColors", "Invertir colores"));
        chkInvertColors.setSelected(false);

        CheckBox chkDithering = new CheckBox(msg(bundle, "tool.pngToGameBoy.dithering", "Aplicar dithering (mejor para degradados/fotos)"));
        chkDithering.setSelected(true);

        CheckBox chkIncludeConst = new CheckBox(msg(bundle, "tool.pngToGameBoy.includeConst", "Incluir const"));
        chkIncludeConst.setSelected(true);

        CheckBox chkIncludeDefines = new CheckBox(msg(bundle, "tool.pngToGameBoy.includeDefines", "Incluir #defines"));
        chkIncludeDefines.setSelected(false);

        VBox optionsBox = new VBox(8);
        optionsBox.setPadding(new Insets(10));
        optionsBox.getChildren().addAll(
            new Label(msg(bundle, "tool.pngToGameBoy.arrayName", "Nombre del array:")),
            txtArrayName,
            new Label(msg(bundle, "tool.pngToGameBoy.exportMode", "Modo de exportación:")),
            comboExportMode,
            new Label(msg(bundle, "tool.pngToGameBoy.width", "Ancho (pixels):")),
            spinWidth,
            new Label(msg(bundle, "tool.pngToGameBoy.height", "Alto (pixels):")),
            spinHeight,
            new Label(msg(bundle, "tool.pngToGameBoy.contrast", "Contraste:")),
            contrastBox,
            chkInvertColors,
            chkDithering,
            tilemapOptions,
            new Separator(),
            chkIncludeConst,
            chkIncludeDefines
        );

        // === CENTER-RIGHT: Preview ===
        Canvas previewCanvas = new Canvas(180, 144);
        previewCanvas.setStyle("-fx-border-color: #cccccc; -fx-border-width: 1;");
        VBox previewBox = new VBox(5,
            new Label(msg(bundle, "tool.pngToGameBoy.preview", "Vista previa:")),
            previewCanvas
        );
        previewBox.setPadding(new Insets(10));

        HBox centerBox = new HBox(15, optionsBox, previewBox);
        centerBox.setPadding(new Insets(10));

        // === BOTTOM: Code output ===
        TextArea outputArea = new TextArea();
        outputArea.setEditable(false);
        outputArea.setWrapText(false);
        outputArea.setPrefRowCount(8);

        // === BUTTONS ===
        Button btnExport = new Button(msg(bundle, "tool.pngToGameBoy.buttonExport", "Exportar a proyecto"));
        Button btnClipboard = new Button(msg(bundle, "tool.pngToGameBoy.buttonClipboard", "Copiar al portapapeles"));
        Button btnCancel = new Button(msg(bundle, "tool.pngToGameBoy.buttonCancel", "Cancelar"));

        HBox buttonBox = new HBox(10, btnExport, btnClipboard, btnCancel);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);
        buttonBox.setPadding(new Insets(10));

        // === EVENT HANDLERS ===
        btnSelectFile.setOnAction(e -> {
            FileChooser chooser = new FileChooser();
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(t("tool.png.filterPng", "Imágenes PNG"), "*.png"));
            if (currentProjectDir != null && currentProjectDir.isDirectory()) {
                chooser.setInitialDirectory(currentProjectDir);
            }
            File file = chooser.showOpenDialog(currentWindow());
            if (file != null) {
                selectedPng = file;
                lblFileSelected.setText(file.getName());
                updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                             sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode);
            }
        });

        // Update preview when options change
        txtArrayName.textProperty().addListener((obs, oldV, newV) -> 
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));
        comboExportMode.valueProperty().addListener((obs, oldV, newV) -> 
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));
        spinWidth.valueProperty().addListener((obs, oldV, newV) -> 
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));
        spinHeight.valueProperty().addListener((obs, oldV, newV) -> 
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));
        sliderContrast.valueProperty().addListener((obs, oldV, newV) -> 
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));
        chkInvertColors.selectedProperty().addListener((obs, oldV, newV) -> 
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));
        chkDithering.selectedProperty().addListener((obs, oldV, newV) -> 
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));
        chkIncludeConst.selectedProperty().addListener((obs, oldV, newV) -> 
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));
        chkIncludeDefines.selectedProperty().addListener((obs, oldV, newV) -> 
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight, 
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));
        chkCgbFlips.selectedProperty().addListener((obs, oldV, newV) ->
            updatePreview(previewCanvas, outputArea, txtArrayName, spinWidth, spinHeight,
                         sliderContrast, chkInvertColors, chkDithering, chkIncludeConst, chkIncludeDefines, comboExportMode));

        btnExport.setOnAction(e -> exportToProject(currentProjectDir, outputArea, onExported));
        btnClipboard.setOnAction(e -> copyToClipboard(outputArea));
        btnCancel.setOnAction(e -> requestClose());

        // === LAYOUT ===
        VBox root = new VBox(10,
            fileBox,
            new Separator(),
            centerBox,
            new Label(msg(bundle, "tool.pngToGameBoy.output", "Código C generado:")),
            outputArea,
            buttonBox
        );
        root.setPadding(new Insets(10));
        rootNode = root;

        return root;
    }

    private Window currentWindow() {
        if (rootNode != null && rootNode.getScene() != null) {
            return rootNode.getScene().getWindow();
        }
        return null;
    }

    private void updatePreview(Canvas canvas, TextArea outputArea, TextField txtArrayName, 
                              Spinner<Integer> spinWidth, Spinner<Integer> spinHeight,
                              Slider sliderContrast, CheckBox chkInvertColors, CheckBox chkDithering,
                              CheckBox chkIncludeConst, CheckBox chkIncludeDefines,
                              ComboBox<String> comboExportMode) {
        if (selectedPng == null) {
            outputArea.setText(t("tool.png.selectFirst", "Selecciona un PNG primero"));
            drawPreviewError(canvas);
            return;
        }

        try {
            boolean isTilemap = comboExportMode.getItems().indexOf(comboExportMode.getValue()) == 1;

            if (isTilemap) {
                // Modo Tilemap: convertir a tilemap
                BufferedImage image = ImageIO.read(selectedPng);
                if (image == null) {
                    throw new IOException(t("tool.png.unreadable", "No se puede leer el archivo PNG"));
                }

                tilemapResult = tilemapConverter.convertImageToTilemap(
                    image,
                    (int) sliderContrast.getValue(),
                    chkInvertColors.isSelected(),
                    chkDithering.isSelected(),
                    chkCgbFlips.isSelected()
                );
                lblTileCount.setText(java.text.MessageFormat.format(chkCgbFlips.isSelected()
                        ? msg(bundle, "tool.pngToGameBoy.tileCount.flips", "{0} tiles únicos ({1} sin reutilizar espejados)")
                        : msg(bundle, "tool.pngToGameBoy.tileCount", "{0} tiles únicos"),
                    tilemapResult.getTileCount(), tilemapResult.getTileCountWithoutFlips()));

                String headerCode = tilemapFormatter.generateHeaderFile(txtArrayName.getText(), tilemapResult);
                String sourceCode = tilemapFormatter.generateSourceFile(txtArrayName.getText(), tilemapResult);
                
                outputArea.setText(headerCode + "\n// ========== SOURCE FILE ==========\n" + sourceCode);
                drawPreviewFromTilemap(canvas);
            } else {
                // Modo Bitmap plano
                GameBoyBitmapExportOptions opts = new GameBoyBitmapExportOptions(
                    txtArrayName.getText(),
                    spinWidth.getValue(),
                    spinHeight.getValue(),
                    false, // useGameBoyColor
                    chkIncludeConst.isSelected(),
                    chkIncludeDefines.isSelected(),
                    (int) sliderContrast.getValue(),
                    chkInvertColors.isSelected(),
                    "Generado por Samaruc",
                    chkDithering.isSelected()
                );

                convertedData = bitmapConverter.convertPngTo2bpp(selectedPng, opts);
                String cCode = formatter.formatAsC(convertedData, opts);
                outputArea.setText(cCode);

                drawPreview(canvas, opts);
            }
        } catch (IOException ex) {
            outputArea.setText("ERROR: " + ex.getMessage());
            drawPreviewError(canvas);
        } catch (IllegalArgumentException ex) {
            outputArea.setText("ERROR: " + ex.getMessage());
            drawPreviewError(canvas);
        }
    }

    private void drawPreview(Canvas canvas, GameBoyBitmapExportOptions opts) {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());

        if (convertedData == null) return;

        double scale = Math.min(
            canvas.getWidth() / opts.width(),
            canvas.getHeight() / opts.height()
        );

        GameBoyColorQuantizer quantizer = new GameBoyColorQuantizer();
        
        // Desempaquetar y visualizar pixels
        int pixelIdx = 0;
        for (int y = 0; y < opts.height() && pixelIdx < convertedData.length; y++) {
            for (int x = 0; x < opts.width(); x += 4) {
                int lowByte = convertedData[pixelIdx] & 0xFF;
                int highByte = convertedData[pixelIdx + 1] & 0xFF;
                pixelIdx += 2;

                for (int bit = 0; bit < 4 && x + bit < opts.width(); bit++) {
                    int bitPos = 7 - bit;
                    int colorIdx = 0;
                    
                    if ((lowByte & (1 << bitPos)) != 0) colorIdx |= 1;
                    if ((highByte & (1 << bitPos)) != 0) colorIdx |= 2;

                    int rgb = quantizer.getRgb(colorIdx);
                    int r = (rgb >> 16) & 0xFF;
                    int g = (rgb >> 8) & 0xFF;
                    int b = rgb & 0xFF;
                    
                    gc.setFill(Color.color(r / 255.0, g / 255.0, b / 255.0));
                    gc.fillRect((x + bit) * scale, y * scale, scale, scale);
                }
            }
        }
    }

    private void drawPreviewError(Canvas canvas) {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.LIGHTGRAY);
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        gc.setFill(Color.GRAY);
        gc.setFont(javafx.scene.text.Font.font(12));
        gc.fillText(t("tool.png.invalid", "PNG no válido"), 50, 50);
    }

    private void drawPreviewFromTilemap(Canvas canvas) {
        if (tilemapResult == null) {
            drawPreviewError(canvas);
            return;
        }

        // Dibujar tilemap reconstruido
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());

        double scaleX = canvas.getWidth() / (tilemapResult.getMapWidth() * 8.0);
        double scaleY = canvas.getHeight() / (tilemapResult.getMapHeight() * 8.0);

        GameBoyColorQuantizer quantizer = new GameBoyColorQuantizer();
        byte[] mapData = tilemapResult.getMapData();
        byte[] tileData = tilemapResult.getTileData();

        // Procesar cada tile
        for (int tileY = 0; tileY < tilemapResult.getMapHeight(); tileY++) {
            for (int tileX = 0; tileX < tilemapResult.getMapWidth(); tileX++) {
                int mapIdx = tileY * tilemapResult.getMapWidth() + tileX;
                int tileIdx = mapData[mapIdx] & 0xFF;
                int tileDataOffset = tileIdx * 16;
                int attribute = tilemapResult.getAttributeData().map(a -> a[mapIdx] & 0xFF).orElse(0);
                boolean flipX = (attribute & 0x20) != 0;
                boolean flipY = (attribute & 0x40) != 0;

                // Dibujar pixels de este tile (con los espejos de Game Boy Color)
                for (int y = 0; y < 8; y++) {
                    int row = flipY ? 7 - y : y;
                    int lowByte = tileData[tileDataOffset + row * 2] & 0xFF;
                    int highByte = tileData[tileDataOffset + row * 2 + 1] & 0xFF;

                    for (int x = 0; x < 8; x++) {
                        int bitPos = flipX ? x : 7 - x;
                        int colorIdx = 0;
                        if ((lowByte & (1 << bitPos)) != 0) colorIdx |= 1;
                        if ((highByte & (1 << bitPos)) != 0) colorIdx |= 2;

                        int rgb = quantizer.getRgb(colorIdx);
                        int r = (rgb >> 16) & 0xFF;
                        int g = (rgb >> 8) & 0xFF;
                        int b = rgb & 0xFF;

                        gc.setFill(Color.color(r / 255.0, g / 255.0, b / 255.0));
                        gc.fillRect((tileX * 8 + x) * scaleX, (tileY * 8 + y) * scaleY, scaleX, scaleY);
                    }
                }
            }
        }
    }


    private void copyToClipboard(TextArea outputArea) {
        String text = outputArea.getText();
        if (text.isEmpty()) return;

        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    }

private void exportToProject(File currentProjectDir, TextArea outputArea,
                                Consumer<File> onExported) {
        if (currentProjectDir == null || !currentProjectDir.exists()) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.initOwner(currentWindow());
            alert.setTitle(t("alert.project.notOpen.title", "Proyecto no abierto"));
            alert.setContentText(t("tool.png.noProject", "Abre un proyecto para poder exportar el código."));
            alert.showAndWait();
            return;
        }

        String code = outputArea.getText();
        if (selectedPng == null || code.isEmpty() || code.startsWith("ERROR")) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.initOwner(currentWindow());
            alert.setTitle(t("tool.png.invalidConversion.title", "Conversión no válida"));
            alert.setContentText(t("tool.png.invalidConversion.body", "Realiza una conversión válida antes de exportar."));
            alert.showAndWait();
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(t("tool.png.filterC", "Cabecera / fuente C"), "*.h", "*.c"));
        chooser.setInitialDirectory(currentProjectDir);

        // Determinar nombre por defecto según modo
        boolean isTilemap = tilemapResult != null;
        chooser.setInitialFileName(isTilemap ? "tilemap.h" : "bitmap.h");

        File selected = chooser.showSaveDialog(currentWindow());
        if (selected == null) return;

        try {
            if (isTilemap) {
                // Exportar tilemap como .h y .c
                String baseName = selected.getName();
                if (baseName.endsWith(".h")) {
                    baseName = baseName.substring(0, baseName.length() - 2);
                } else if (baseName.endsWith(".c")) {
                    baseName = baseName.substring(0, baseName.length() - 2);
                }

                String headerCode = tilemapFormatter.generateHeaderFile(baseName, tilemapResult);
                String sourceCode = tilemapFormatter.generateSourceFile(baseName, tilemapResult);

                File headerFile = new File(selected.getParent(), baseName + ".h");
                File sourceFile = new File(selected.getParent(), baseName + ".c");

                Files.write(headerFile.toPath(), headerCode.getBytes(StandardCharsets.UTF_8));
                Files.write(sourceFile.toPath(), sourceCode.getBytes(StandardCharsets.UTF_8));

                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.initOwner(currentWindow());
                alert.setTitle(t("tool.png.exported.title", "Exportado"));
                alert.setContentText(t("tool.pngToGameBoy.exported.tilemap", "Tilemap exportado a:") + "\n" + headerFile.getName() + "\n" + sourceFile.getName());
                alert.showAndWait();

                onExported.accept(headerFile);
            } else {
                // Exportar bitmap como un único archivo
                Files.write(selected.toPath(), code.getBytes(StandardCharsets.UTF_8));
                Alert alert = new Alert(Alert.AlertType.INFORMATION);
                alert.initOwner(currentWindow());
                alert.setTitle(t("tool.png.exported.title", "Exportado"));
                alert.setContentText(t("tool.png.exported.code", "Código exportado a: ") + selected.getName());
                alert.showAndWait();

                onExported.accept(selected);
            }

            requestClose();
        } catch (IOException ex) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.initOwner(currentWindow());
            alert.setTitle("Error");
            alert.setContentText(t("tool.png.exportError", "No se pudo exportar: ") + ex.getMessage());
            alert.showAndWait();
        }
    }

    private String t(String key, String defaultValue) {
        return msg(bundle, key, defaultValue);
    }

    private String msg(ResourceBundle bundle, String key, String defaultValue) {
        if (bundle == null) return defaultValue;
        try {
            return bundle.getString(key);
        } catch (Exception e) {
            return defaultValue;
        }
    }
}
