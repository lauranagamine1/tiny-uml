/**
 * Copyright 2007 Wei-ju Wu
 *
 * This file is part of TinyUML.
 *
 * TinyUML is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * TinyUML is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with TinyUML; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA  02110-1301  USA
 */
package org.tinyuml.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;
import org.tinyuml.draw.Label;
import org.tinyuml.draw.DiagramElement;
import org.tinyuml.draw.LabelChangeListener;
import org.tinyuml.draw.Connection;
import org.tinyuml.model.UmlModel;
import org.tinyuml.model.Relation;
import org.tinyuml.model.RelationType;
import org.tinyuml.umldraw.structure.ClassElement;
import org.tinyuml.umldraw.structure.ComponentElement;
import org.tinyuml.umldraw.structure.PackageElement;
import org.tinyuml.umldraw.structure.Association;
import org.tinyuml.umldraw.structure.Dependency;
import org.tinyuml.umldraw.structure.Inheritance;
import org.tinyuml.umldraw.shared.NoteElement;
import org.tinyuml.umldraw.shared.UmlConnection;
import org.tinyuml.umldraw.shared.UmlDiagramElement;
import org.tinyuml.util.AppCommandListener;
import org.tinyuml.umldraw.structure.StructureDiagram;
import org.tinyuml.model.UmlModelImpl;
import org.tinyuml.ui.commands.ModelReader;
import org.tinyuml.ui.commands.ModelWriter;
import org.tinyuml.ui.commands.PngExporter;
import org.tinyuml.ui.commands.SvgExporter;
import org.tinyuml.ui.diagram.DiagramEditor;
import org.tinyuml.ui.diagram.EditorMouseEvent;
import org.tinyuml.ui.diagram.EditorStateListener;
import org.tinyuml.ui.diagram.SelectionListener;
import org.tinyuml.util.ApplicationResources;
import org.tinyuml.util.MethodCall;

/**
 * This class implements the Application frame. The top-level UI elements are
 * created here. Application events that affect the entire application are
 * handled here, local event handlers are also installed.
 *
 * @author Wei-ju Wu
 * @version 1.0
 */


public class AppFrame extends JFrame
implements EditorStateListener, AppCommandListener, SelectionListener {

  private JTabbedPane tabbedPane;
  private JLabel coordLabel = new JLabel("    ");
  private JLabel memLabel = new JLabel("    ");
  private JLabel elementCountLabel = new JLabel("    ");
  private UmlModel umlModel;
  private DiagramEditor currentEditor;
  private transient Timer timer = new Timer();
  private transient StaticStructureEditorToolbarManager staticToolbarManager;
  private transient EditorCommandDispatcher editorDispatcher;
  private transient MainToolbarManager toolbarmanager;
  private transient MenuManager menumanager;
  private transient File currentFile;
  private LinkedList<DiagramEditor> diagramEditors;
  private Collection<DiagramElement> lastCopiedElements;
  private transient Map<String, MethodCall> selectorMap =
    new HashMap<String, MethodCall>();


  /**
   * Reset the transient values for serialization.
   * @param stream an ObjectInputStream
   * @throws IOException if I/O error occured
   * @throws ClassNotFoundException if class was not found
   */
  @SuppressWarnings("PMD.UnusedFormalParameter")
  private void readObject(ObjectInputStream stream)
    throws IOException, ClassNotFoundException {
    timer = new Timer();
    staticToolbarManager = null;
    editorDispatcher = null;
    toolbarmanager = null;
    menumanager = null;
    currentFile = null;
    initSelectorMap();
  }

 

  /**
   * Creates a new instance of AppFrame.
   */
  public AppFrame() {
	
	diagramEditors = new LinkedList<DiagramEditor>();
	lastCopiedElements = null;
		
    setTitle(getResourceString("application.title"));
    setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
    editorDispatcher = new EditorCommandDispatcher(this);

    getContentPane().add(createEditorArea(), BorderLayout.CENTER);

    installMainToolbar();
    installMenubar();
    installStatusbar();

    addWindowListener(new WindowAdapter() {
      /**
       * {@inheritDoc}
       */
      public void windowClosing(WindowEvent e) {
        quitApplication();
      }
    });
    newModel();
    pack();
    scheduleMemTimer();
    initSelectorMap();
    //setExtendedState(JFrame.MAXIMIZED_BOTH);
  }
 
  
 


  /**
   * Returns the currently displayed editor.
   * @return the current editor
   */
  public DiagramEditor getCurrentEditor() {
	  return currentEditor;
	  //int currentTabIndex = tabbedPane.getSelectedIndex();		
	  //return diagramEditors.get(currentTabIndex);
  }
  /**
   * Returns the last collection of items ready to copy. 
   * @return Collection of items ready to copy
   */
  public Collection<DiagramElement> getElementsToCopy(){
	  return lastCopiedElements;
  }
  /**
   * Returns the menu manager.
   * @return the menu manager
   */
  public MenuManager getMenuManager() {
    return menumanager;
  }

  /**
   * Creates the tabbed pane for the editor area.
   * @return the tabbed pane
   */
  private JTabbedPane createEditorArea() {
    tabbedPane = new JTabbedPane();
    tabbedPane.setPreferredSize(new Dimension(800, 600));
    return tabbedPane;
  }

  /**
   * Creates an editor for the specified diagram and adds it to the tabbed
   * pane.
   * @param diagram the diagram
   */
  private void createEditor(StructureDiagram diagram) {
    currentEditor = new DiagramEditor(this, diagram);
    currentEditor.addEditorStateListener(this);
    currentEditor.addSelectionListener(this);
    currentEditor.addAppCommandListener(editorDispatcher);
    currentEditor.addAppCommandListener(this);
    JScrollPane spane = new JScrollPane(currentEditor);
    JPanel editorPanel = new JPanel(new BorderLayout());
    spane.getVerticalScrollBar().setUnitIncrement(10);
    spane.getHorizontalScrollBar().setUnitIncrement(10);
    staticToolbarManager = new StaticStructureEditorToolbarManager();
    JToolBar toolbar = staticToolbarManager.getToolbar();
    staticToolbarManager.addCommandListener(editorDispatcher);
    editorPanel.add(spane, BorderLayout.CENTER);
    editorPanel.add(toolbar, BorderLayout.NORTH);
    final Component comp = tabbedPane.add(diagram.getLabelText(), editorPanel);
    diagram.addNameLabelChangeListener(new LabelChangeListener() {
      /** {@inheritDoc} */
      public void labelTextChanged(Label label) {
        tabbedPane.setTitleAt(tabbedPane.indexOfComponent(comp),
                              label.getText());
      }
    });
    updateElementCount();
  }

  /**
   * Adds the tool bar.
   */
  private void installMainToolbar() {
    toolbarmanager = new MainToolbarManager();
    toolbarmanager.addCommandListener(this);
    toolbarmanager.addCommandListener(editorDispatcher);
    getContentPane().add(toolbarmanager.getToolbar(), BorderLayout.NORTH);
  }

  /**
   * Adds the menubar.
   */
  private void installMenubar() {
    menumanager = new MenuManager();
    menumanager.addCommandListener(this);
    menumanager.addCommandListener(editorDispatcher);
    setJMenuBar(menumanager.getMenuBar());
  }

  /**
   * Adds a status bar.
   */
  private void installStatusbar() {
    JPanel statusbar = new JPanel(new BorderLayout());
    statusbar.add(coordLabel, BorderLayout.WEST);
    statusbar.add(elementCountLabel, BorderLayout.CENTER);
    statusbar.add(memLabel, BorderLayout.EAST);
    getContentPane().add(statusbar, BorderLayout.SOUTH);
  }

  /**
   * Returns the specified resource as a String object.
   * @param property the property name
   * @return the property value
   */
  private String getResourceString(String property) {
    return ApplicationResources.getInstance().getString(property);
  }

  // ************************************************************************
  // **** Event listeners
  // *****************************************

  // ************************************************************************
  // **** EditorStateListener
  // *****************************************

  /**
   * {@inheritDoc}
   */
  public void mouseMoved(EditorMouseEvent event) {
    coordLabel.setText(String.format("(%.1f, %.1f)", event.getX(),
      event.getY()));
  }

  /**
   * {@inheritDoc}
   */
  public void stateChanged(DiagramEditor editor) {
    updateMenuAndToolbars(editor);
    updateElementCount();
  }

  /**
   * {@inheritDoc}
   */
  public void elementAdded(DiagramEditor editor) {
    // spring loading is implemented here
    staticToolbarManager.doClick("SELECT_MODE");
    updateMenuAndToolbars(editor);
    updateElementCount();
  }

  /**
   * {@inheritDoc}
   */
  public void elementRemoved(DiagramEditor editor) {
    updateMenuAndToolbars(editor);
    updateElementCount();
  }

  /**
   * Query the specified editor state and set the menu and the toolbars
   * accordingly.
   * @param editor the editor
   */
  private void updateMenuAndToolbars(DiagramEditor editor) {
    menumanager.enableMenuItem("UNDO", editor.canUndo());
    menumanager.enableMenuItem("REDO", editor.canRedo());
    toolbarmanager.enableButton("UNDO", editor.canUndo());
    toolbarmanager.enableButton("REDO", editor.canRedo());
  }

  // ************************************************************************
  // **** SelectionListener
  // *****************************************

  /**
   * {@inheritDoc}
   */
  public void selectionStateChanged() {
    boolean hasSelection = getCurrentEditor().getSelectedElements().size() > 0;
   
    menumanager.enableMenuItem("CUT", hasSelection);
    menumanager.enableMenuItem("COPY", hasSelection);
     
    menumanager.enableMenuItem("DELETE", hasSelection);
   
    toolbarmanager.enableButton("CUT", hasSelection);
    toolbarmanager.enableButton("COPY", hasSelection);
     
    toolbarmanager.enableButton("DELETE", hasSelection);
  }

  // ************************************************************************
  // **** CommandListener
  // *****************************************

  /**
   * Initializes the selector map.
   */
  private void initSelectorMap() {
    try {
      selectorMap.put("NEW_MODEL", new MethodCall(
        getClass().getMethod("newModel")));
      selectorMap.put("OPEN_MODEL", new MethodCall(
        getClass().getMethod("openModel")));
      selectorMap.put("SAVE_AS", new MethodCall(
        getClass().getMethod("saveAs")));
      selectorMap.put("SAVE", new MethodCall(
        getClass().getMethod("save")));
      selectorMap.put("EXPORT_GFX", new MethodCall(
        getClass().getMethod("exportGfx")));
      
      selectorMap.put("CUT", new MethodCall(
    	getClass().getMethod("cut")));
      selectorMap.put("COPY", new MethodCall(
    	getClass().getMethod("copy")));
      selectorMap.put("PASTE", new MethodCall(
        getClass().getMethod("paste")));
      
      selectorMap.put("DELETE", new MethodCall(
        getClass().getMethod("delete")));
      selectorMap.put("EDIT_SETTINGS", new MethodCall(
        getClass().getMethod("editSettings")));
      selectorMap.put("QUIT", new MethodCall(
        getClass().getMethod("quitApplication")));
      selectorMap.put("ABOUT", new MethodCall(
        getClass().getMethod("about")));
      selectorMap.put("HELP_CONTENTS", new MethodCall(
        getClass().getMethod("displayHelpContents")));
    } catch (NoSuchMethodException ex) {
      ex.printStackTrace();
    }
  }

  /**
   * {@inheritDoc}
   */
  public void handleCommand(String command) {
    MethodCall methodcall = selectorMap.get(command);
    if (methodcall != null) {
      methodcall.call(this);
    } else {
      System.out.println("not handled: " + command);
    }
  }

  /**
   * Call this method to exit this application in a clean way.
   */
  public void quitApplication() {
    if (canQuit()) {
      timer.cancel();
      timer.purge();
      dispose();
      Thread.currentThread().interrupt();
    }
  }

  /**
   * Checks if application can be quit safely.
   * @return true if can quit safely, false otherwise
   */
  private boolean canQuit() {
    if (currentEditor.canUndo()) {
      return JOptionPane.showConfirmDialog(this,
        ApplicationResources.getInstance().getString("confirm.quit.message"),
        ApplicationResources.getInstance().getString("confirm.quit.title"),
        JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
    return true;
  }

  /**
   * Opens the settings editor.
   */
  public void editSettings() {
    System.out.println("EDIT SETTINGS");
  }

  /**
   * Creates a new model.
   */
  public void newModel() {
    if (canCreateNewModel()) {
      umlModel = new UmlModelImpl();
      StructureDiagram diagram = new StructureDiagram(umlModel);
      umlModel.addDiagram(diagram);
      diagram.setLabelText("Class diagram 1");
      tabbedPane.removeAll();
      createEditor(diagram);
      updateElementCount();
    }
  }

  /**
   * Determines if a new model can be created.
   * @return true the model can be created, false otherwise
   */
  private boolean canCreateNewModel() {
    if (currentEditor != null && currentEditor.canUndo()) {
      return JOptionPane.showConfirmDialog(this,
        ApplicationResources.getInstance().getString("confirm.new.message"),
        ApplicationResources.getInstance().getString("confirm.new.title"),
        JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
    return true;
  }

  /**
   * Sets up and starts the timer task.
   */
  private void scheduleMemTimer() {
    TimerTask task = new TimerTask() {
      public void run() {
        SwingUtilities.invokeLater(new Runnable() {
          public void run() {
            memLabel.setText(getMemString());
          }
        });
      }
    };
    // every 5 seconds
    timer.schedule(task, 2000, 5000);
  }

  /**
   * Creates the memory information string.
   * @return the memory status string
   */
  private String getMemString() {
    long free = Runtime.getRuntime().freeMemory();
    long total = Runtime.getRuntime().totalMemory();
    long used = total - free;
    used /= (1024 * 1024);
    total /= (1024 * 1024);
    return String.format("used: %dM total: %dM   ", used, total);
  }

  /**
   * Updates the element count label in the status bar.
   */
  private void updateElementCount() {
    if (currentEditor == null) {
      elementCountLabel.setText("");
      System.out.println("[Element Count] No current editor available");
      return;
    }
    
    StructureDiagram diagram = currentEditor.getDiagram();
    if (diagram == null) {
      elementCountLabel.setText("");
      System.out.println("[Element Count] No diagram available");
      return;
    }
    
    System.out.println("[Element Count] Starting count update...");
    
    int classCount = 0;
    int componentCount = 0;
    int packageCount = 0;
    int noteCount = 0;
    int associationCount = 0;
    int dependencyCount = 0;
    int compositionCount = 0;
    int aggregationCount = 0;
    int inheritanceCount = 0;
    int interfaceRealizationCount = 0;
    int noteConnectorCount = 0;
    
    // Count all elements in the diagram
    int totalChildren = diagram.getChildren().size();
    System.out.println("[Element Count] Total children in diagram: " + totalChildren);
    
    for (DiagramElement element : diagram.getChildren()) {
      if (element instanceof ClassElement) {
        classCount++;
      } else if (element instanceof ComponentElement) {
        componentCount++;
      } else if (element instanceof PackageElement) {
        packageCount++;
      } else if (element instanceof NoteElement) {
        noteCount++;
      } else if (element instanceof Connection) {
        // Count connection types
        if (element instanceof UmlConnection) {
          UmlConnection umlConn = (UmlConnection) element;
          Relation relation = (Relation) umlConn.getModelElement();
          if (relation != null) {
            // Try to determine relation type from the connection instance
            if (element instanceof Association) {
              Association assoc = (Association) element;
              Association.AssociationType assocType = assoc.getAssociationType();
              if (assocType == Association.AssociationType.COMPOSITION) {
                compositionCount++;
              } else if (assocType == Association.AssociationType.AGGREGATION) {
                aggregationCount++;
              } else {
                associationCount++;
              }
            } else if (element instanceof Dependency) {
              dependencyCount++;
            } else if (element instanceof Inheritance) {
              inheritanceCount++;
            } else {
              // For other connection types, check by class name
              String className = element.getClass().getSimpleName();
              if (className.contains("InterfaceRealization")) {
                interfaceRealizationCount++;
              } else if (className.contains("NoteConnection")) {
                noteConnectorCount++;
              } else {
                associationCount++;
              }
            }
          }
        }
      }
    }
    
    // Calculate total
    int totalElements = classCount + componentCount + packageCount + noteCount
        + associationCount + dependencyCount + compositionCount + aggregationCount
        + inheritanceCount + interfaceRealizationCount + noteConnectorCount;
    
    // Log individual counts
    System.out.println("[Element Count] Breakdown:");
    System.out.println("  Classes: " + classCount);
    System.out.println("  Components: " + componentCount);
    System.out.println("  Packages: " + packageCount);
    System.out.println("  Notes: " + noteCount);
    System.out.println("  Associations: " + associationCount);
    System.out.println("  Dependencies: " + dependencyCount);
    System.out.println("  Compositions: " + compositionCount);
    System.out.println("  Aggregations: " + aggregationCount);
    System.out.println("  Inheritances: " + inheritanceCount);
    System.out.println("  Interface Realizations: " + interfaceRealizationCount);
    System.out.println("  Note Connectors: " + noteConnectorCount);
    System.out.println("  Total: " + totalElements);
    
    // Build the count string in the format: Total Items : 06; Package:02, Class:02; Component: 02
    StringBuilder countText = new StringBuilder();
    countText.append("Total Items : ").append(String.format("%02d", totalElements));
    
    // Add categories separated by semicolons with extra spacing, with comma-separated items within each group
    boolean firstItem = true;
    
    // Group 1: Packages and Classes (comma-separated if both present)
    boolean hasPackageOrClass = false;
    if (packageCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("Package:").append(String.format("%02d", packageCount));
      firstItem = false;
      hasPackageOrClass = true;
    }
    
    if (classCount > 0) {
      if (hasPackageOrClass) {
        countText.append(", ");
      } else if (!firstItem) {
        countText.append(" ;  ");
      }
      countText.append("Class:").append(String.format("%02d", classCount));
      firstItem = false;
    }
    
    // Group 2: Components
    if (componentCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("Component:").append(String.format("%02d", componentCount));
      firstItem = false;
    }
    
    // Group 3: Notes
    if (noteCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("Note:").append(String.format("%02d", noteCount));
      firstItem = false;
    }
    
    // Group 4: Associations
    if (associationCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("Association:").append(String.format("%02d", associationCount));
      firstItem = false;
    }
    
    // Group 5: Dependencies
    if (dependencyCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("Dependency:").append(String.format("%02d", dependencyCount));
      firstItem = false;
    }
    
    // Group 6: Compositions
    if (compositionCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("Composition:").append(String.format("%02d", compositionCount));
      firstItem = false;
    }
    
    // Group 7: Aggregations
    if (aggregationCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("Aggregation:").append(String.format("%02d", aggregationCount));
      firstItem = false;
    }
    
    // Group 8: Inheritances
    if (inheritanceCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("Inheritance:").append(String.format("%02d", inheritanceCount));
      firstItem = false;
    }
    
    // Group 9: Interface Realizations
    if (interfaceRealizationCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("InterfaceRealization:").append(String.format("%02d", interfaceRealizationCount));
      firstItem = false;
    }
    
    // Group 10: Note Connectors
    if (noteConnectorCount > 0) {
      if (!firstItem) countText.append(" ;  ");
      countText.append("NoteConnector:").append(String.format("%02d", noteConnectorCount));
      firstItem = false;
    }
    
    String finalText = countText.toString();
    elementCountLabel.setText(finalText);
    System.out.println("[Element Count] Status bar text: " + finalText);
    System.out.println("[Element Count] Count update completed.");
  }

  /**
   * Exports graphics as SVG.
   */
  public void exportGfx() {
    JFileChooser fileChooser = new JFileChooser();
    fileChooser.setDialogTitle(getResourceString("dialog.exportgfx.title"));
    FileNameExtensionFilter svgFilter = new FileNameExtensionFilter(
      "Scalable Vector Graphics file (*.svg)", "svg");
    FileNameExtensionFilter pngFilter = new FileNameExtensionFilter(
      "Portable Network Graphics file (*.png)", "png");
    fileChooser.addChoosableFileFilter(svgFilter);
    fileChooser.addChoosableFileFilter(pngFilter);
    fileChooser.setAcceptAllFileFilterUsed(false);
    if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
      if (fileChooser.getFileFilter() == svgFilter) {
        try {
          SvgExporter exporter = new SvgExporter();
          exporter.writeSVG(getCurrentEditor(), fileChooser.getSelectedFile());
        } catch (IOException ex) {
          JOptionPane.showMessageDialog(this, ex.getMessage(),
            getResourceString("error.exportgfx.title"),
            JOptionPane.ERROR_MESSAGE);
        }
      } else if (fileChooser.getFileFilter() == pngFilter) {
        try {
          PngExporter exporter = new PngExporter();
          exporter.writePNG(getCurrentEditor(), fileChooser.getSelectedFile());
        } catch (IOException ex) {
          JOptionPane.showMessageDialog(this, ex.getMessage(),
            getResourceString("error.exportgfx.title"),
            JOptionPane.ERROR_MESSAGE);
        }
      }
    }
  }

  /**
   * Returns the FileFilter for the TinyUML serialized model files.
   * @return the FileFilter
   */
  private FileNameExtensionFilter createModelFileFilter() {
    return new FileNameExtensionFilter(
      "TinyUML serialized model file (*.tsm)", "tsm");
  }

  /**
   * Opens a TinyUML model.
   */
  public void openModel() {
    if (canOpen()) {
      JFileChooser fileChooser = new JFileChooser();
      fileChooser.setDialogTitle(getResourceString("dialog.openmodel.title"));
      fileChooser.addChoosableFileFilter(createModelFileFilter());
      if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
        try {
          currentFile = fileChooser.getSelectedFile();
          umlModel = ModelReader.getInstance().readModel(currentFile);
          tabbedPane.removeAll();
          createEditor((StructureDiagram) umlModel.getDiagrams().get(0));
          updateFrameTitle();
          updateElementCount();
        } catch (IOException ex) {
          JOptionPane.showMessageDialog(this, ex.getMessage(),
            getResourceString("error.readfile.title"),
            JOptionPane.ERROR_MESSAGE);
        }
      }
    }
  }

  /**
   * Checks if application can be quit safely.
   * @return true if can quit safely, false otherwise
   */
  private boolean canOpen() {
    if (currentEditor.canUndo()) {
      return JOptionPane.showConfirmDialog(this,
        ApplicationResources.getInstance().getString("confirm.open.message"),
        ApplicationResources.getInstance().getString("confirm.open.title"),
        JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
    return true;
  }

  /**
   * Saves the model with a file chooser.
   */
  public void saveAs() {
    JFileChooser fileChooser = new JFileChooser();
    fileChooser.setDialogTitle(getResourceString("dialog.saveas.title"));
    fileChooser.addChoosableFileFilter(createModelFileFilter());
    if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
      currentFile = saveModelFile(fileChooser.getSelectedFile());
      updateFrameTitle();
    }
  }

  /**
   * Saves immediately if possible.
   */
  public void save() {
    if (currentFile == null) {
      saveAs();
    } else {
      saveModelFile(currentFile);
    }
  }

  /**
   * Writes the current model file. The returned file is different if the input
   * file does not have the tsm extension.
   * @param file the file to write
   * @return the file that was written
   */
  private File saveModelFile(File file) {
    File result = null;
    try {
      result = ModelWriter.getInstance().writeModel(this, file, umlModel);
      currentEditor.clearUndoManager();
      updateMenuAndToolbars(currentEditor);
    } catch (IOException ex) {
      ex.printStackTrace();
      JOptionPane.showMessageDialog(this, ex.getMessage(),
        getResourceString("error.savefile.title"), JOptionPane.ERROR_MESSAGE);
    }
    return result;
  }

  /**
   * Sets the frame title according to the current working file.
   */
  private void updateFrameTitle() {
    if (currentFile != null) {
      setTitle(ApplicationResources.getInstance()
        .getString("application.title") + " [" + currentFile.getName() + "]");
    } else {
      setTitle(ApplicationResources.getInstance()
        .getString("application.title"));
    }
  }
  /**
   * cut the current selection.
   */
  public void cut(){
	  copy();
	  delete();
	  selectionStateChanged();
  }
  /**
   * Keeps track of the last copied elements (the ones selected when
   * Ctrl+C was used).
   * Creado para cumplir con la solicitud E de la tarea.
   */
  public void copy(){
	  boolean hasSelection = getCurrentEditor().getSelectedElements().size() > 0;

	  if(hasSelection)
	    lastCopiedElements = getCurrentEditor().getSelectedElements();

	  //adicionalmente, hay que habilitar el bot�n PASTE!
	  menumanager.enableMenuItem("PASTE", hasSelection);
	  toolbarmanager.enableButton("PASTE", hasSelection);
  }
  /**
   * paste the current selection.
   */
  public void paste(){
		getCurrentEditor().pasteElement(lastCopiedElements);
  }
  /**
   * Deletes the current selection.
   */
  public void delete() {
    getCurrentEditor().deleteSelection();
  }

  /**
   * Shows the about dialog.
   */
  public void about() {
    JOptionPane.showMessageDialog(this, getResourceString("dialog.about.text"),
      getResourceString("dialog.about.title"), JOptionPane.INFORMATION_MESSAGE);
  }

  /**
   * Displays the help contents.
   */
  public void displayHelpContents() {
    try {
      URI helpUri = new URI("http://www.tinyuml.org/Wikka/UserDocs");
      Desktop.getDesktop().browse(helpUri);
    } catch (IOException ex) {
      JOptionPane.showMessageDialog(this,
        getResourceString("error.nohelp.message"),
        getResourceString("error.nohelp.title"),
        JOptionPane.ERROR_MESSAGE);
    } catch (URISyntaxException ignore) {
      ignore.printStackTrace();
    }
  }
}
