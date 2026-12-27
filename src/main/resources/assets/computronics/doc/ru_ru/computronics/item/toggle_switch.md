# Тумблер переключатель для панели

ПКМ по переключателю на [панели](../block/control_panel.md) меняет состояние. Выход равен 15 или 0. В Lua доступны `getState(id)`, `setState(id, boolean)` и `press(id)`. Нажатие вызывает `panel_switch(address, id, on, player, x, y)`.
