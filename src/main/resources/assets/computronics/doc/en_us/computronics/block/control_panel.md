# Modular Control Panel

Mount the panel on a floor, wall or ceiling. Sneak while placing it to choose the opposite side of the block. Right-click an empty grid cell with the screwdriver to adjust the height and tilt.

## Mounting and wiring

Sneak and right-click in the air with a part to cycle its size. Right-click the front of the panel to mount it. Use the screwdriver on a part to change its color, label or size. Type `|` for a line break. Sneak and right-click with the screwdriver to cycle sizes, or left-click with it to remove the part.

[Buttons](../item/mini_button.md), [hold buttons](../item/hold_button.md) and switches output 15 while active and 0 otherwise. [Lamps](../item/mini_lamp.md) and displays accept input. Use a [signal wire](../item/signal_wire.md) on the back of the panel to link parts directly or through a [connector](connector.md).

## OpenComputers

Connect an OC cable to access `control_panel`. Coordinates start at (1, 1) in the top left. A part keeps the ID of its top-left cell, `(y - 1) * 8 + x`. Aim at it with the screwdriver to see the ID.

* `getComponents()` lists mounted parts. `getComponent(id)` returns one part. `findComponent(x, y)` returns its ID or nil.
* `getState(id)` reads a lamp, switch or button. `setState(id, boolean)` sets a lamp or switch. `press(id)` simulates a click.
* `getInput(id)` reads a lamp or display's wire input. `getValue(id)` returns the displayed text. `setValue(id, value)` stores a number or string to display when unwired.
* `getColor(id)` and `setColor(id, rgb)` use 24-bit RGB. `getLabel(id)` and `setLabel(id, text)` work on all parts except displays. Server settings may restrict colors and text length.
* `reset()` turns off software-controlled lamps and blanks displays. Wire inputs still apply.

The server limits Lua updates across all computers using the panel. By default you can make 20 changes in 20 game ticks. If a call returns `nil, "panel update limit reached"`, wait and retry. Reading values and setting an unchanged value do not use this budget.

## Events

* `panel_button(address, id, player, x, y)`
* `panel_hold(address, id, down, player, x, y)`
* `panel_switch(address, id, on, player, x, y)`

The player name is empty when Lua calls `press`.
