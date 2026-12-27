# Hold Button

Mount the button on a [control panel](../block/control_panel.md). Hold right-click with an empty hand while aiming at the button. The red port on the back outputs 15 while pressed and 0 after release. The button releases five game ticks after the last press received by the server.

OpenComputers receives `panel_hold(address, id, down, player, x, y)`. The value of `down` is true on press and false on release. Left-click the button with a screwdriver to remove it.
