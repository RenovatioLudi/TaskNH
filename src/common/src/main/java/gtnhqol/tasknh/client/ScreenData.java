package gtnhqol.tasknh.client;

import gtnhqol.tasknh.client.ui.ScrollPane;
import gtnhqol.tasknh.data.Task;
import java.util.UUID;

/** What the window shows, kept across its rebuilds (gui/TaskNHGuiData.java). */
final class ScreenData {

    Task.Status activeTab = Task.Status.OPEN;
    UUID selected;
    boolean createMode;
    /** The task being filled in create mode. */
    Task draft;
    String searchQuery = "";
    boolean searchExpanded;
    boolean trackCountExpanded;
    UUID checklistCountExpanded;
    UUID checklistRenaming;
    final ScrollPane.Memory listScroll = new ScrollPane.Memory();
    final ScrollPane.Memory detailScroll = new ScrollPane.Memory();
    /** Detail scroll of the task a subtask was opened from, restored by the link back to it. */
    final ScrollPane.Memory parentScroll = new ScrollPane.Memory();
    UUID parentScrollOwner;

    private void resetForm() {
        detailScroll.scroll = 0;
        trackCountExpanded = false;
        checklistCountExpanded = null;
        checklistRenaming = null;
    }

    void selectTask(UUID id) {
        selected = id;
        createMode = false;
        draft = null;
        resetForm();
    }

    void enterCreateMode() {
        selected = null;
        createMode = true;
        draft = new Task(UUID.randomUUID(), "", "", Task.Status.OPEN);
        resetForm();
    }

    void clear() {
        selected = null;
        createMode = false;
        draft = null;
        resetForm();
        parentScrollOwner = null;
    }
}
