# Panel Toggle Switch

Right-click a switch on a [control panel](../block/control_panel.md) to toggle it. Its output is 15 when on and 0 when off. Lua can use `getState(id)`, `setState(id, boolean)` and `press(id)`. A click sends `panel_switch(address, id, on, player, x, y)`.
