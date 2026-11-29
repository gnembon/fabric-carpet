# Inventory and Items API

## Manipulating inventories of blocks and entities

Most functions in this category require inventory as the first argument. Inventory could be specified by an entity, 
or a block, or position (three coordinates) of a potential block with inventory, or can be preceded with inventory
type.
Inventory type can be `null` (default), `'enderchest'` denoting player enderchest storage, or `'equipment'` applying to 
entities hand and armour pieces. Then the type can be followed by entity, block or position coordinates.
For instance, player enderchest inventory requires 
two arguments, keyword `'enderchest'`, followed by the player entity argument, (or a single argument as a string of a
form: `'enderchest_steve'` for legacy support). If your player name starts with `'enderchest_'`, first of all, tough luck, 
but then it can be always accessed by passing a player
entity value. If all else fails, it will try to identify first three arguments as coordinates of a block position of
a block inventory. Player inventories can also be called by their name. 

A few living entities can have both: their regular inventory, and their equipment inventory. 
Player's regular inventory already contains the equipment, but you can access the equipment part as well, as well as 
their enderchest separately. For entity types that only have
their equipment inventory, the equipment is returned by default (`null` type).

If that's confusing see examples under `inventory_size` on how to access inventories. All other `inventory_...()` functions 
use the same scheme.

When their inventory argument is a screen value, `inventory_size`, `inventory_has_items`, `inventory_get`,
`inventory_set`, `inventory_find`, `inventory_remove` and `drop_item` automatically dock calls from tasks onto the
server thread, including lookup and validation. This also supports a leading `null` inventory type.
The calling task waits for the result or error; calls already on the server thread execute directly.

Block, coordinate, entity, equipment and ender-chest arguments are not automatically docked.
 
 If the entity or a block doesn't have 
an inventory, all API functions typically do nothing and return null.

Most items returned are in the form of a triple of item name, count, and the full nbt of an item. When saving an item, if the
nbt is provided, it overrides the item type provided in the name.

### `item_list(tag?)`

With no arguments, returns a list of all items in the game. With an item tag provided, list items matching the tag, or `null` if tag is not valid.

### `item_tags(item, tag?)`

Returns list of tags the item belongs to, or, if tag is provided, `true` if an item matches the tag, `false` if it doesn't and `null` if that's not a valid tag

Throws `unknown_item` if item doesn't exist.

### `stack_limit(item)`

Returns number indicating what is the stack limit for the item. Its typically 1 (non-stackable), 16 (like buckets), 
or 64 - rest. It is recommended to consult this, as other inventory API functions ignore normal stack limits, and 
it is up to the programmer to keep it at bay. As of 1.13, game checks for negative numbers and setting an item to 
negative is the same as empty.

Throws `unknown_item` if item doesn't exist.

<pre>
stack_limit('wooden_axe') => 1
stack_limit('ender_pearl') => 16
stack_limit('stone') => 64
</pre>

### `recipe_data(item, type?)`, `recipe_data(recipe, type?)`

returns all recipes matching either an `item`, or represent actual `recipe` name. In vanilla datapack, for all items
that have one recipe available, the recipe name is the same as the item name but if an item has multiple recipes, its
direct name can be different.

Recipe type can take one of the following options:
 * `'crafting'` - default, crafting table recipe
 * `'smelting'` - furnace recipe
 * `'blasting'` - blast furnace recipe
 * `'smoking'` - smoker recipe
 * `'campfire_cooking'` - campfire recipe
 * `'stonecutting'` - stonecutter recipe
 * `'smithing'` - smithing table (1.16+)
 
 The return value is a list of available recipes (even if there is only one recipe available). Each recipe contains of
 an item triple of the crafting results as a list of item stacks, list of ingredients, each containing a list of possible variants of the
 ingredients in this slot, as item ids, or `null` if it is a shaped recipe and a given slot in the patterns is left
 empty, and recipe specification as another list. Possible recipe specs is:
  * `['shaped', width, height]` - shaped crafting. `width` and `height` can be 1, 2 or 3.
  * `['shapeless']` - shapeless crafting
  * `['smelting', duration, xp]` - smelting/cooking recipes
  * `['cutting']` - stonecutter recipe
  * `['special']` - special crafting recipe, typically not present in the crafting menu
  * `['custom']` - other recipe types

Also note that some recipes leave some products in the crafting window, and these can be determined using
 `crafting_remaining_item()` function 
  
 Examples:
 <pre>
 recipe_data('iron_ingot_from_nuggets')
 recipe_data('iron_ingot')
 recipe_data('glass', 'smelting')
 </pre>

### `crafting_remaining_item(item)`

returns `null` if the item has no remaining item in the crafting window when used as a crafting ingredient, or an
item tuple that serves as a replacement after crafting is done. Currently, it can only be buckets and glass bottles.

### `inventory_size(inventory)`

Returns the size of the inventory for the entity or block in question. Returns null if the block or entity don't 
have an inventory.

<pre>
inventory_size(player()) => 43
inventory_size('enderchest', player()) => 27 // enderchest
inventory_size('equipment', player()) => 6 // equipment
inventory_size(null, player()) => 43  // default inventory for players

inventory_size(x,y,z) => 27 // chest
inventory_size(block(pos)) => 5 // hopper

horse = spawn('horse', x, y, z);
inventory_size(horse); => 2 // default horse inventory
inventory_size('equipment', horse); => 6 // unused horse equipment inventory
inventory_size(null, horse); => 2 // default horse

creeper = spawn('creeper', x, y, z);
inventory_size(creeper); => 6 // default creeper inventory is equipment since it has no other
inventory_size('equipment', creeper); => 6 // unused horse equipment inventory
inventory_size(null, creeper); => 6 // creeper default is its equipment
</pre>

### `inventory_has_items(inventory)`

Returns true, if the inventory is not empty, false if it is empty, and null, if its not an inventory.

<pre>    inventory_has_items(player()) => true
    inventory_has_items(x,y,z) => false // empty chest
    inventory_has_items(block(pos)) => null // stone
</pre>

### `inventory_get(inventory, slot)`

Returns the item in the corresponding inventory slot, or null if slot empty or inventory is invalid. You can use 
negative numbers to indicate slots counted from 'the back'.

<pre>
inventory_get(player(), 0) => null // nothing in first hotbar slot
inventory_get(x,y,z, 5) => ['stone', 1, {id:"minecraft:stone"}]
inventory_get(player(), -1) => ['diamond_pickaxe', 1, {components:{"minecraft:damage":4},id:"minecraft:diamond_pickaxe"}] // slightly damaged diamond pick in the offhand
</pre>

### `inventory_set(inventory, slot, count, item?, nbt?)`

Modifies or sets a stack in inventory. specify count 0 to empty the slot. If item is not specified, keeps existing 
item, just modifies the count. If item is provided - replaces current item. If nbt is provided - uses the tag to create the item fully
ignoring the item name. If nbt is provided and count is not null, the sets the custom count on the tag from the count parameter.
If count is `null` and item is `null`, an item is entirely defined by the `nbt` parameter. Returns previous stack in that slot.

<pre>
inventory_set(player(), 0, 0) => ['stone', 64, {id:"minecraft:stone"}] // player had a stack of stone in first hotbar slot
inventory_set(player(), 0, 6) => ['diamond', 64, {id:"minecraft:diamond"}] // changed stack of diamonds in player slot to 6
inventory_set(player(), 0, 1, 'diamond_axe','{components:{"minecraft:damage":5},id:"minecraft:diamond_axe"}') => null //added slightly damaged diamond axe to first player slot
inventory_set(player(), 0, null, null, '{components:{"minecraft:damage":5},id:"minecraft:diamond_axe"}') => null // same effect as above
</pre>

### `inventory_find(inventory, item, start_slot?, ), inventory_find(inventory, null, start_slot?)`

Finds the first slot with a corresponding item in the inventory, or if queried with null: the first empty slot. 
Returns slot number if found, or null otherwise. Optional start_slot argument allows to skip all preceeding slots 
allowing for efficient (so not slot-by-slot) inventory search for items.

<pre>
inventory_find(player(), 'stone') => 0 // player has stone in first hotbar slot
inventory_find(player(), null) => null // player's inventory has no empty spot
while( (slot = inventory_find(p, 'diamond', slot)) != null, 41, drop_item(p, slot) )
    // spits all diamonds from player inventory wherever they are
inventory_drop(x,y,z, 0) => 64 // removed and spawned in the world a full stack of items
</pre>

Throws `unknown_item` if item doesn't exist.

### `inventory_remove(inventory, item, amount?)`

Removes amount (defaults to 1) of item from inventory. If the inventory doesn't have the defined amount, nothing 
happens, otherwise the given amount of items is removed wherever they are in the inventory. Returns boolean 
whether the removal operation was successful. Easiest way to remove a specific item from player inventory 
without specifying the slot.

<pre>
inventory_remove(player(), 'diamond') => 1 // removed diamond from player inventory
inventory_remove(player(), 'diamond', 100) => 0 // player doesn't have 100 diamonds, nothing happened
</pre>

### `drop_item(inventory, slot, amount?, )`

Drops the items from indicated inventory slot, like player that Q's an item or villager, that exchanges food. 
You can Q items from block inventories as well. default amount is 0 - which is all from the slot. 
NOTE: hoppers are quick enough to pick all the queued items from their inventory anyways. 
Returns size of the actual dropped items.

<pre>
inventory_drop(player(), 0, 1) => 1 // Q's one item on the ground
inventory_drop(x,y,z, 0) => 64 // removed and spawned in the world a full stack of items
</pre>

## Screens

A screen value represents a player's server-side menu, such as an inventory, chest or crafting table.
It can refer to an existing menu or one created by a script.

The menu functions below automatically dock calls from tasks onto the server thread when they access live menu
state, and wait for the result or error. 
 Reading cached `name`, `type` or `player` properties does not
dock.

Short container and workstation snippets below assume the relevant menu is already open; closing it to type a chat
command changes the current menu. The event-based examples under **Screen example scripts** run after a normal
interaction opens the relevant menu.

### `current_screen(player)`

Returns a screen value for the online player's current server-side menu, without opening or replacing it.
When no container is open, this is the player's `inventory` menu, including equipment and the **2x2 crafting grid**.
That menu is available even when the client is not displaying its inventory GUI.

Screen values compare equal when they refer to the same player and menu session. A handle becomes stale when the
menu is closed or replaced, or the player disconnects or respawns. Reopening the same container does not revive
old handles. `screen_property(screen, 'open')` tests whether the handle is still active, not whether a client GUI
is visible.

Use the screen in `inventory_get`, `inventory_size` and other inventory functions. Screen slot indices differ from
player inventory indices; `screen_property(screen, 'slots')` describes the mapping. The extra final inventory slot
is the cursor stack, accessible with `inventory_get(screen, -1)`.

For example, find the menu slot corresponding to the player's first hotbar slot rather than assuming it is slot 0:

<pre>
s = current_screen(player());
slot = first(screen_property(s, 'slots'),
    _:'player_inventory' && _:'inventory_slot' == 0);
if(slot != null, print(inventory_get(s, slot:'index')));
</pre>

### `screen_action(screen, action, data?)`

Performs an interaction through vanilla menu logic, including slot restrictions, stack limits, crafting remainders,
trading costs and result-slot effects. Changes are synchronized with the client. In contrast, `inventory_set` and
`inventory_remove` directly edit stacks and do **not** perform crafting or trading.

`data` is a map. Supported actions and their fields are:

| `action` | `data` fields |
|---|---|
| `pickup` | `slot`, optional `button`: 0 for left click (default), 1 for right click. |
| `quick_move` | `slot`, optional `button` (0 or 1). Equivalent to shift-clicking. |
| `swap` | `slot`, optional `button`: hotbar index 0-8 (default 0), or 40 for the offhand. |
| `throw` | `slot`, optional `button`: 0 for one item (default), 1 for the stack. |
| `clone` | `slot`, optional `button` (must be 2). Requires creative inventory privileges. |
| `pickup_all` | `slot`, optional `button` (0 or 1). Collect matching items into the cursor stack. |
| `quick_craft` | `slot`, `quick_craft_stage` (0: begin, 1: add a slot, 2: finish), optional `button` (0: distribute, 1: one per slot, 2: creative fill). |
| `button` | `button`: the menu's button index, for example an enchanting option or stonecutter recipe. |
| `select_recipe` | `recipe`: recipe identifier, optional `craft_all` (default false). Places a learned recipe into a compatible crafting or furnace menu. |
| `select_trade` | `trade`: zero-based index from the merchant's offers. Selects the offer and moves available payment items into its input slots. |
| `rename` | `name`: anvil item name; an empty string removes a custom name. |
| `beacon_effects` | Optional `primary` and `secondary` effect identifiers, or `null` for no effect. Vanilla validates the selection and payment. |

For slot actions, use a nonnegative menu slot index, or `null` to click outside the menu. The cursor's inventory index
`-1` is **not** a clickable slot. A drag uses a begin action with `slot: null`, one or more add-slot actions, and a finish
action with `slot: null`.

Every action also accepts an optional `state_id`, obtained from `screen_property(screen, 'state_id')`. If the menu's
inventory state has changed since that snapshot, the action is rejected instead of acting on stale contents.

The result is a map with `status`, `reason` and `state_id`:

* `processed`: the interaction was processed. This can be a valid no-op; inspect the resulting slots to confirm an outcome.
* `cancelled`: a callback cancelled the interaction.
* `rejected`: the action could not be performed. `reason` is `stale_screen`, `stale_state`, `dead`, `spectator`,
  `invalid_menu` or `not_allowed`.

`reason` is `null` for processed/cancelled actions. `state_id` is the resulting inventory state ID, or `null` if the
screen is no longer active. Unknown actions, invalid argument types, out-of-range indices and inappropriate menu types
raise an expression error.

With a chest open, shift-click its first slot using an inventory state guard:

<pre>
s = current_screen(player());
state = screen_property(s, 'state_id');
result = screen_action(s, 'quick_move', {'slot' -> 0, 'state_id' -> state});
print(result);
</pre>

Selecting a recipe does not collect its output. Taking the result slot performs the actual crafting and consumes
ingredients. For example, with enough planks and the crafting-table recipe learned, the following uses the player's
2x2 grid without opening a GUI:

<pre>
s = current_screen(player());
grid = screen_property(s, 'crafting_grid');
if(screen_property(s, 'type') == 'inventory',
    result = screen_action(s, 'select_recipe', {'recipe' -> 'crafting_table'});
    if(result:'status' == 'processed',
        screen_action(s, 'quick_move', {'slot' -> grid:'result_slot'})
    )
);
</pre>

Recipes can also be assembled with ordinary slot actions using the grid indices and patterns from `recipe_data()`.
The inventory menu remains 2x2; it cannot place a recipe that requires a 3x3 crafting table.

### `screen_callback(screen, callback)`

Attaches or replaces this app's callback for a menu. Pass `null` to detach it. Obtain a handle in the calling app with
`current_screen()` or `create_screen()`; callbacks cannot be assigned using another app's handle.

The callback has the same `(screen, player, action, data)` signature described below. Repeatedly obtaining a handle
and setting its callback replaces the previous subscription rather than accumulating listeners. Multiple apps can
observe the same menu independently. A callback is not recursively invoked while it is already running.

Subscriptions end when the menu closes or the app unloads. Unloading an observer does not close a menu obtained with
`current_screen()`. Screens created by the app are closed when it unloads.

For example, log ordinary clicks while cancelling shift-clicks:

<pre>
s = current_screen(player());
screen_callback(s, _(screen, p, action, data) -> (
    if(action == 'quick_move', return('cancel'));
    if(action == 'pickup', print(p, ['slot', data:'slot', 'button', data:'button']));
    null
));
</pre>

Use `screen_callback(s, null)` to detach this callback.

### `create_screen(player, type, name, callback?)`

Creates and opens a screen for a `player`.
These are standalone menus, not menus attached to a world block. For world-dependent workstation behavior,
interact with the actual workstation and obtain its menu with `current_screen()`.

Available `type`s:

* `anvil`
* `beacon`
* `blast_furnace`
* `brewing_stand`
* `cartography_table`
* `crafting`
* `enchantment`
* `furnace`
* `generic_3x3`
* `generic_9x1`
* `generic_9x2`
* `generic_9x3`
* `generic_9x4`
* `generic_9x5`
* `generic_9x6`
* `grindstone`
* `hopper`
* `lectern`
* `loom`
* `merchant`
* `shulker_box`
* `smithing`
* `smoker`
* `stonecutter`

The `name` parameter can be a formatted text and will be displayed at the top of the screen.
Some screens like the lectern or beacon screen don't show it.

Optionally, a `callback` function can be passed as the fourth argument.
This functions needs to have four parameters:
`_(screen, player, action, data) -> ...`

The `screen` parameter is the screen value of the screen itself.
`player` is the player who interacted with the screen.
`action` is a string corresponding to the interaction type.
Can be any of the following:

Slot interactions:

* `pickup`
* `quick_move`
* `swap`
* `clone`
* `throw`
* `quick_craft`
* `pickup_all`

The `data` for this interaction is a map, with a `slot` and `button` value.
`slot` is the slot index of the slot that was clicked.
When holding an item in the cursor stack and clicking inside the screen,
but not in a slot, this is -1.
If clicked outside the screen (where it would drop held items), this value is null.
The `button` is the mouse button used to click the slot.

For the `swap` action, the `button` is the number key 0-8 for a certain hotbar slot.

For the `quick_craft` action, the `data` also contains the `quick_craft_stage`,
which is either 0 (beginning of quick crafting), 1 (adding item to slot) or 2 (end of quick crafting).

Other interactions:

* `button` Pressing a button in certain screens that have button elements (enchantment table, lectern, loom and stonecutter)
The `data` provides a `button`, which is the index of the button that was pressed.
Note that for lecterns, this index can be certain a value above 100, for jumping to a certain page.
This can come from formatted text inside the book, with a `change_page` click event action.

* `close` Triggers when the screen gets closed. No `data` provided. The handle is already marked closed.
To open another screen from this callback, schedule that operation for later.

* `select_recipe` When clicking on a recipe in the recipe book.
`data` contains a `recipe`, which is the identifier of the clicked recipe,
as well as `craft_all`, which is a boolean specifying whether
shift was pressed when selecting the recipe.

* `slot_update` Gets called **after** a slot has changed contents. `data` provides a `slot` and `stack`.

* `data_update` Reports a menu data-field change. `data` contains the numeric `property` index and its integer `value`.

* `select_trade`, `rename`, and `beacon_effects` Report their corresponding requests before they take effect.
Their data fields match `screen_action()`.

By returning a string `'cancel'` in the callback function,
the screen interaction can be cancelled.
This doesn't work for `close`, `slot_update` or `data_update` notifications.

The `create_screen` function returns a `screen` value,
which can be used in all inventory related functions to access the screens' slots.
The screen inventory covers all slots in the screen and the player inventory.
The last slot is the cursor stack of the screen,
meaning that using `-1` can be used to modify the stack the players' cursor is holding.

### `close_screen(screen)`

Closes the screen of the given screen value.
Returns `true` if the screen was closed.
If the screen is already closed, returns `false`.
Stale handles never close a newer menu. Closing runs vanilla cleanup, including returning crafting inputs and cursor
items to the player's inventory or dropping them when required. Closing the player's inventory menu also clears its
crafting grid; obtain a new handle afterwards.

### `screen_property(screen, property)`

### `screen_property(screen, property, value)`

Queries or modifies a certain `property` of a `screen`.
The `property` is a string with the name of the property.
When called with `screen` and `property` parameter, returns the current value of the property.
When specifying a `value`,
the property will be assigned the new `value` and synced with the client.

**Options for `property` string:**

| `property` | Required screen type | Type | Description |
|---|---|---|---|
| `name` | **All** | text/null | The name specified to `create_screen()`, or `null` for a handle obtained with `current_screen()`. Read-only. |
| `open` | **All** | boolean | Whether this handle still represents the active menu. Read-only. |
| `type` | **All** | string | Menu type identifier; `inventory` for the player's own menu, `horse`/`nautilus` for mount inventories, or `unknown` for unregistered menu types. Read-only. |
| `player` | **All** | entity | The menu's player. Read-only. |
| `valid` | **All** | boolean | Whether the handle is active and vanilla still allows access to this menu. Read-only. |
| `container_id` | **All** | number | Vanilla container ID. IDs can be reused; use the screen handle to identify a menu session. Read-only. |
| `state_id` | **All** | number | Vanilla inventory state ID, usable as a guard in `screen_action()`. Read-only. |
| `slot_count` | **All** | number | Number of actual menu slots, excluding the extra cursor inventory slot. Read-only. |
| `slots` | **All** | list | Slot metadata maps described below. Read-only snapshot. |
| `cursor` | **All** | item tuple/null | The carried cursor stack. Read-only. |
| `crafting_grid` | inventory/crafting | map/null | `width`, `height`, row-major input `slots`, and `result_slot`; `null` for menus without a crafting grid. Read-only. |
| `recipes` | recipe-book menus/stonecutter | list | Available recipe maps: `recipe`, `result` (possible output stacks), and `button` (stonecutter button index, otherwise `null`). Recipe-book entries are learned recipes that fit the menu. Read-only. |
| `trades` | merchant | list | Offers with `trade`, adjusted `buy` and `buy_second` stacks, `sell`, `uses`, `max_uses`, `xp`, and `available`. Read-only. |
| `patterns` | loom | list | Currently selectable patterns, each with a `pattern` identifier and `button` index. Read-only. |
| `fuel_progress` | furnace/smoker/blast_furnace | number | Current value of the fuel indicator. |
| `max_fuel_progress` | furnace/smoker/blast_furnace | number | Maximum value for the full fuel indicator. |
| `cook_progress` | furnace/smoker/blast_furnace | number | Cooking progress indicator value. |
| `max_cook_progress` | furnace/smoker/blast_furnace | number | Maximum value for the cooking progress indicator. |
| `level_cost` | anvil | number | Displayed level cost for the anvil. |
| `page` | lectern | number | Opened page in the lectern screen. |
| `beacon_level` | beacon | number | The power level of the beacon screen. This affects how many effects under primary power are grayed out. Should be a value between 0-5. |
| `primary_effect` | beacon | number | The effect id of the primary effect. This changes the effect icon on the button on the secondary power side next to the regeneration effect. |
| `secondary_effect` | beacon | number | The effect id of the secondary effect. This seems to change nothing, but it exists. |
| `brew_time` | brewing_stand | number | The brewing time indicator value. This goes from 0 to 400. |
| `brewing_fuel` | brewing_stand | number | The fuel indicator progress. Values range between 0 to 20. |
| `enchantment_power_x` | enchantment | number | The level cost of the shown enchantment. Replace `x` with 1, 2 or 3 (e.g. `enchantment_power_2`) to target the first, second or third enchantment. |
| `enchantment_id_x` | enchantment | number | The id of the enchantment shown (replace `x` with the enchantment slot 1/2/3). |
| `enchantment_level_x` | enchantment | number | The enchantment level of the enchantment. |
| `enchantment_seed` | enchantment | number | The seed of the enchanting screen. This affects the text shown in the standard Galactic alphabet. |
| `banner_pattern` | loom | number | The selected banner pattern inside the loom. |
| `stonecutter_recipe` | stonecutter | number | The selected recipe in the stonecutter. |

Each entry in `slots` contains `index` (menu slot), `inventory_slot` (backing inventory index), `player_inventory`
(whether it belongs to the player's inventory), `section`, GUI coordinates `x`/`y`, `active`, `may_pickup`, and
`max_count`. Sections include `input`, `result`, `container`, `inventory`, `hotbar`, `equipment` and `fuel`.
Item-specific placement rules and stack limits are enforced by vanilla when an action runs.

Only `name`, `type`, `player`, `open` and `valid` can be queried on a stale handle. Other properties raise an
expression error after the menu session ends. Property setters are direct data edits; use menu actions when normal
player behavior, such as paying an anvil cost or activating a beacon, is required.

For example, with a stonecutter open and stone in its input slot, use the recipe metadata to find the button for
stone bricks instead of hardcoding an index:

<pre>
s = current_screen(player());
choice = first(screen_property(s, 'recipes'),
    first(_:'result', _:0 == 'stone_bricks') != null);
if(choice == null,
    print('Stone bricks are not available for the current input.')
,
    print(screen_action(s, 'button', {'button' -> choice:'button'}))
);
</pre>

This selects the output preview. Taking the result slot with `pickup` or `quick_move` performs the cutting and
consumes the input.

### Screen example scripts

Each example below is a separate app; load only the one you want, then open the matching block or villager normally.
The block-interaction event fires after activation, so its screen handle can be captured immediately. The
entity-interaction event fires before activation, so that example obtains the menu on the following tick.

These minimal examples use the main inventory and hotbar; move relevant offhand stacks there first. Keep the cursor
and crafting grid empty and allow space for results. Menus stay open for inspection. Rejected actions raise an error;
partial changes are not rolled back.

<details>
<summary>Crafting a learned recipe: one chest</summary>

Open a crafting table with the chest recipe unlocked and eight matching planks. Recipe placement fills the grid;
shift-clicking the result crafts the chest into the player inventory.

<pre>
__on_player_interacts_with_block(p, hand, b, face, hit) ->
    if(str(b) == 'crafting_table', schedule(1, '_craft_chest', current_screen(p)));

_ok(result) -> if(result:'status' != 'processed', throw(result));

_craft_chest(s) -> (
    if(!s, throw('The menu closed.'));
    output = screen_property(s, 'crafting_grid'):'result_slot';
    _ok(screen_action(s, 'select_recipe', {'recipe' -> 'chest'}));
    if(inventory_get(s, output) == null, throw('Not enough planks.'));
    _ok(screen_action(s, 'quick_move', {'slot' -> output}));
    if(inventory_get(s, output) != null, throw('No room for the chest.'))
);
</pre>
</details>

<details>
<summary>Crafting an unlearned recipe: manually assemble a chest</summary>

Open a crafting table with at least eight oak planks in one stack. Right-clicks place one plank in each cell around
the center. No recipe unlock is needed unless the limited-crafting gamerule is enabled. The numbers below are
row-major grid positions, not menu slot IDs; use `recipe_data()` for other patterns.

<pre>
__on_player_interacts_with_block(p, hand, b, face, hit) ->
    if(str(b) == 'crafting_table', schedule(1, '_craft_chest', current_screen(p)));

_ok(result) -> if(result:'status' != 'processed', throw(result));

_craft_chest(s) -> (
    if(!s, throw('The menu closed.'));
    grid = screen_property(s, 'crafting_grid');
    source = first(filter(screen_property(s, 'slots'), _:'player_inventory'),
        stack = inventory_get(s, _:'index');
        stack != null && stack:0 == 'oak_planks' && stack:1 >= 8);
    if(source == null, throw('Need a stack of at least eight oak planks.'));
    _ok(screen_action(s, 'pickup', {'slot' -> source:'index'}));
    for([0, 1, 2, 3, 5, 6, 7, 8],
        _ok(screen_action(s, 'pickup', {'slot' -> grid:'slots':_, 'button' -> 1}))
    );
    if(screen_property(s, 'cursor') != null,
        _ok(screen_action(s, 'pickup', {'slot' -> source:'index'}))
    );
    output = grid:'result_slot';
    if(inventory_get(s, output) == null, throw('The recipe produced no result.'));
    _ok(screen_action(s, 'quick_move', {'slot' -> output}));
    if(inventory_get(s, output) != null, throw('No room for the chest.'))
);
</pre>
</details>

<details>
<summary>Open a chest and collect its stone into the player inventory</summary>

Open a chest or trapped chest. Filtering out player slots prevents moving the player's stone back into the chest.
Single and double chests use the same code; anything that cannot fit stays in the chest.

<pre>
__on_player_interacts_with_block(p, hand, b, face, hit) ->
    if(str(b) == 'chest' || str(b) == 'trapped_chest', schedule(1, '_take_stone', current_screen(p)));

_ok(result) -> if(result:'status' != 'processed', throw(result));
_stone(stack) -> if(stack == null || stack:0 != 'stone', 0, stack:1);

_take_stone(s) -> (
    if(!s, throw('The menu closed.'));
    moved = 0;
    for(filter(screen_property(s, 'slots'), !_:'player_inventory'),
        slot = _:'index';
        before = _stone(inventory_get(s, slot));
        if(before > 0,
            _ok(screen_action(s, 'quick_move', {'slot' -> slot}));
            moved += before - _stone(inventory_get(s, slot))
        )
    );
    print(screen_property(s, 'player'), str('Collected %d stone; any unmoved stone remains in the chest.', moved))
);
</pre>
</details>

<details>
<summary>Open a chest and deposit all of the player's stone</summary>

Open a chest or trapped chest. This is the reverse operation: scan only player slots and shift-click every stone
stack. If the chest fills up, the remaining stone stays with the player.

<pre>
__on_player_interacts_with_block(p, hand, b, face, hit) ->
    if(str(b) == 'chest' || str(b) == 'trapped_chest', schedule(1, '_store_stone', current_screen(p)));

_ok(result) -> if(result:'status' != 'processed', throw(result));
_stone(stack) -> if(stack == null || stack:0 != 'stone', 0, stack:1);

_store_stone(s) -> (
    if(!s, throw('The menu closed.'));
    moved = 0;
    left = 0;
    for(filter(screen_property(s, 'slots'), _:'player_inventory'),
        slot = _:'index';
        before = _stone(inventory_get(s, slot));
        if(before > 0,
            _ok(screen_action(s, 'quick_move', {'slot' -> slot}));
            after = _stone(inventory_get(s, slot));
            moved += before - after;
            left += after
        )
    );
    print(screen_property(s, 'player'), str('Deposited %d stone; %d remain with the player.', moved, left))
);
</pre>
</details>

<details>
<summary>Combine all resin clumps into resin blocks</summary>

Open a crafting table with the resin-block recipe unlocked. `craft_all` fills a batch, and shift-clicking the result
crafts it. Repeat because one batch may not fit every clump in the inventory. Nine clumps make one block;
fewer than nine are left untouched.

<pre>
__on_player_interacts_with_block(p, hand, b, face, hit) ->
    if(str(b) == 'crafting_table', schedule(1, '_craft_resin', current_screen(p)));

_ok(result) -> if(result:'status' != 'processed', throw(result));
_clumps(s) -> reduce(inventory_get(s), _a + if(_ != null && _:0 == 'resin_clump', _:1, 0), 0);

_craft_resin(s) -> (
    if(!s, throw('The menu closed.'));
    output = screen_property(s, 'crafting_grid'):'result_slot';
    initial = _clumps(s);
    loop(floor(initial / 9),
        before = _clumps(s);
        if(before < 9, break());
        _ok(screen_action(s, 'select_recipe', {'recipe' -> 'resin_block', 'craft_all' -> true}));
        _ok(screen_action(s, 'quick_move', {'slot' -> output}));
        if(_clumps(s) >= before, throw('No crafting progress; check ingredients and inventory space.'))
    );
    left = _clumps(s);
    print(screen_property(s, 'player'), str('Crafted %d resin blocks; %d clumps remain.', (initial - left) / 9, left))
);
</pre>
</details>

<details>
<summary>Sell carrots and potatoes to a farmer until the available trades are exhausted</summary>

Interact with a farmer. Normal farmers **buy** carrots and potatoes for emeralds. This finds whichever matching
offers exist and repeats them until stock, crops or inventory space run out. It uses current prices and measures
progress through `uses`, since one shift-click can complete several trades. It does not wait for restocking.
Unspent crops remain in the input slots until returned or the menu is closed.

<pre>
__on_player_interacts_with_entity(p, e, hand) ->
    if(hand == 'mainhand' && query(e, 'type') == 'villager', schedule(1, '_sell_crops', p));

_ok(result) -> if(result:'status' != 'processed', throw(result));

_sell_crops(p) -> (
    s = current_screen(p);
    if(screen_property(s, 'type') != 'merchant', return(print(p, 'No trading menu opened.')));
    output = first(screen_property(s, 'slots'), _:'section' == 'result'):'index';
    offers = filter(screen_property(s, 'trades'),
        (_:'buy':0 == 'carrot' || _:'buy':0 == 'potato') &&
        _:'buy_second' == null && _:'sell':0 == 'emerald');
    if(length(offers) == 0, throw('No carrot or potato offers.'));
    for(offers,
        index = _:'trade';
        loop(max(0, _:'max_uses' - _:'uses'),
            offer = screen_property(s, 'trades'):index;
            if(!offer:'available', break());
            _ok(screen_action(s, 'select_trade', {'trade' -> index}));
            if(inventory_get(s, output) == null, print(p, 'Not enough crops for this offer.'); break());
            _ok(screen_action(s, 'quick_move', {'slot' -> output}));
            if(screen_property(s, 'trades'):index:'uses' == offer:'uses',
                print(p, 'No trade completed; check inventory space.'); break())
        );
        offer = screen_property(s, 'trades'):index;
        print(p, str('%s: %d uses remain.', offer:'buy':0, max(0, offer:'max_uses' - offer:'uses')))
    )
);
</pre>
</details>

<details>
<summary>Chest click event</summary>

```py
__command() -> (
    create_screen(player(),'generic_9x6',format('db Test'),_(screen, player, action, data) -> (
        print(player('all'),str('%s\n%s\n%s',player,action,data)); //for testing
        if(action=='pickup',
            inventory_set(screen,data:'slot',1,if(inventory_get(screen,data:'slot'),'air','red_stained_glass_pane'));
        );
        'cancel'
    ));
);
```
</details>

<details>
<summary>Anvil text prompt</summary>

```py
// anvil text prompt gui
__command() -> (
    global_screen = create_screen(player(),'anvil',format('r Enter a text'),_(screen, player, action, data)->(
        if(action == 'pickup' && data:'slot' == 2,
            renamed_item = inventory_get(screen,2);
            nbt = renamed_item:2;
            name = parse_nbt(nbt:'display':'Name'):'text';
            if(!name, return('cancel')); //don't accept empty string
            print(player,'Text: ' + name);
            close_screen(screen);
        );
        'cancel'
    ));
    inventory_set(global_screen,0,1,'paper','{display:{Name:\'{"text":""}\'}}');
);

```
</details>

<details>
<summary>Lectern flip book</summary>

```py
// flip book lectern

global_fac = 256/60;
curve(v) -> (
    v = v%360;
    if(v<60,v*global_fac,v<180,255,v<240,255-(v-180)*global_fac,0);
);

hex_from_hue(hue) -> str('#%02X%02X%02X',curve(hue+120),curve(hue),curve(hue+240));

make_char(hue) -> str('{"text":"▉","color":"%s"}',hex_from_hue(hue));

make_page(hue) -> (
    page = '[';
    loop(15, //row
        y = _;
        loop(14, //col
            x = _;
            page += make_char(hue+x*4+y*4) + ',';
        );
    );
    return(slice(page,0,-2)+']');
);


__command() -> (
    screen = create_screen(player(),'lectern','Lectern example (this text is not visible)',_(screen, player, action, data)->(
        if(action=='button',
            print(player,'Button: ' + data:'button');
        );
        'cancel'
    ));

    page_count = 60;
    pages = [];

    loop(page_count,
        hue = _/page_count*360;
        pages += make_page(hue);
    );

    nbt = encode_nbt({
        'pages'-> pages,
        'author'->'-',
        'title'->'-',
        'resolved'->1
    });

    inventory_set(screen,0,1,'written_book',nbt);

    task(_(outer(screen),outer(page_count))->(
        while(screen != null && screen_property(screen,'open'),100000,
            p = (p+1)%page_count;
            screen_property(screen,'page',p);
            sleep(50);
        );
    ));
);

```
</details>

<details>
<summary>generic_3x3 cursor stack</summary>

```py
__command() -> (
    screen = create_screen(player(),'generic_3x3','Title',_(screen, player, action, data) -> (
        if(action=='pickup',
            // set slot to the cursor stack item
            inventory_set(screen,data:'slot',1,inventory_get(screen,-1):0);
        );
        'cancel'
    ));

    task(_(outer(screen))->(
        // keep the cursor stack item blinking
        while(screen_property(screen,'open'),100000,
            inventory_set(screen,-1,1,'red_concrete');
            sleep(500);
            inventory_set(screen,-1,1,'lime_concrete');
            sleep(500);
        );
    ));
);
```
</details>