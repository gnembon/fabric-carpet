__config() -> {
    'scope' -> 'player',
    'command_permission' -> 'players',
    'commands' -> {
        '' -> 'status',
        'status' -> 'status',
        'trace' -> 'trace_dump',
        'start' -> 'start',
        'essentials' -> 'essentials',
        'harvest wood' -> 'harvest_wood',
        'mining caving' -> 'mine_caving',
        'mining branch' -> 'mine_branch',
        'timeout <seconds>' -> 'timeout',
        'stop' -> 'stop'
    },
    'arguments' -> {
        'seconds' -> {'type' -> 'int', 'min' -> 5, 'max' -> 3600, 'suggest' -> [10, 60, 120, 300]}
    }
};

global_ap = null;
global_ap_navigation_log = [];
global_ap_navigation_sequence = 0;
global_ap_navigation_last_write = -100;
global_ap_navigation_log_limit = 400;
// Two minutes of compact per-tick samples, decision changes and events, for inspecting a stall after the fact.
global_ap_history = [];
global_ap_history_span = 2400;
global_ap_history_state = null;
global_ap_directions = [[1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1]];
global_ap_workstations = ['crafting_table', 'furnace'];
global_ap_species = ['oak', 'birch', 'spruce', 'jungle', 'acacia', 'dark_oak', 'cherry', 'pale_oak'];
// Sculk sensors and shriekers are included because stepping or digging next to them can summon a warden.
global_ap_hazards = [
    'lava', 'fire', 'soul_fire', 'magma_block', 'campfire', 'soul_campfire',
    'cactus', 'sweet_berry_bush', 'wither_rose', 'powder_snow', 'pointed_dripstone',
    'sculk_sensor', 'calibrated_sculk_sensor', 'sculk_shrieker'
];
global_ap_tools = {
    'wooden' -> [1, 59], 'golden' -> [0, 32], 'stone' -> [2, 131],
    'copper' -> [3, 190], 'iron' -> [4, 250], 'diamond' -> [5, 1561], 'netherite' -> [6, 2031]
};
// Uses left at which an iron or better pickaxe is set aside for ores only it can harvest.
global_ap_pick_reserve = 32;
// Bootstrap a pickaxe before mining upgrades. Raw food is cooked unless eating is urgent.
global_ap_equipment = ['pickaxe', 'axe', 'sword'];
global_ap_armor = {'chestplate' -> [38, 8], 'leggings' -> [37, 7], 'helmet' -> [39, 5], 'boots' -> [36, 4]};
global_ap_ores = {
    'coal_ore' -> ['coal', 1], 'deepslate_coal_ore' -> ['coal', 1],
    'iron_ore' -> ['iron', 2], 'deepslate_iron_ore' -> ['iron', 2],
    'copper_ore' -> ['copper', 2], 'deepslate_copper_ore' -> ['copper', 2],
    'lapis_ore' -> ['lapis', 2], 'deepslate_lapis_ore' -> ['lapis', 2],
    'gold_ore' -> ['gold', 4], 'deepslate_gold_ore' -> ['gold', 4],
    'redstone_ore' -> ['redstone', 4], 'deepslate_redstone_ore' -> ['redstone', 4],
    'emerald_ore' -> ['emerald', 4], 'deepslate_emerald_ore' -> ['emerald', 4],
    'diamond_ore' -> ['diamond', 4], 'deepslate_diamond_ore' -> ['diamond', 4]
};
global_ap_ore_drops = ['coal', 'raw_iron', 'raw_copper', 'raw_gold', 'lapis_lazuli', 'redstone', 'emerald', 'diamond'];
// Mining strategies: supplies carried below, what is kept back from the chest, and the tunnel layout.
global_ap_meals = ['cooked_beef', 'cooked_porkchop', 'cooked_mutton', 'cooked_chicken', 'cooked_rabbit',
    'cooked_cod', 'cooked_salmon', 'bread'];
global_ap_raw_meals = ['beef', 'porkchop', 'mutton', 'chicken', 'rabbit', 'cod', 'salmon'];
global_ap_mine_meals = 16;
global_ap_mine_torches = 64;
global_ap_mine_sticks = 16;
global_ap_mine_blocks = 128;
global_ap_mine_coal = 32;
global_ap_mine_logs = 32;
// Thrown away below ground rather than carried up once the inventory is nearly full.
global_ap_junk = ['cobblestone', 'cobbled_deepslate', 'stone', 'deepslate', 'dirt', 'coarse_dirt', 'rooted_dirt',
    'grass_block', 'andesite', 'diorite', 'granite', 'tuff', 'calcite', 'gravel', 'netherrack', 'blackstone',
    'end_stone', 'rotten_flesh'];
global_ap_branch_level = -53;
global_ap_branch_length = 30;
global_ap_branch_side = 8;
global_ap_stone = ['stone', 'cobblestone', 'deepslate', 'cobbled_deepslate', 'blackstone'];
global_ap_building = ['dirt', 'coarse_dirt', 'rooted_dirt', 'grass_block', 'moss_block',
    'cobblestone', 'cobbled_deepslate', 'netherrack', 'andesite', 'diorite', 'granite', 'tuff',
    'stone', 'blackstone', 'end_stone', 'calcite'];
global_ap_build_faces = [
    ['up', [0, 1, 0]], ['east', [1, 0, 0]], ['west', [-1, 0, 0]],
    ['south', [0, 0, 1]], ['north', [0, 0, -1]]
];
global_ap_smelts = {
    'beef' -> 'cooked_beef', 'porkchop' -> 'cooked_porkchop', 'mutton' -> 'cooked_mutton',
    'chicken' -> 'cooked_chicken', 'rabbit' -> 'cooked_rabbit', 'cod' -> 'cooked_cod',
    'salmon' -> 'cooked_salmon', 'potato' -> 'baked_potato',
    'raw_iron' -> 'iron_ingot', 'iron_ore' -> 'iron_ingot', 'deepslate_iron_ore' -> 'iron_ingot',
    'raw_copper' -> 'copper_ingot', 'copper_ore' -> 'copper_ingot', 'deepslate_copper_ore' -> 'copper_ingot'
};
global_ap_food_reserve = 20;
global_ap_torch_reserve = 16;
global_ap_dark_light = 7;
global_ap_search_radius = 48;
// Cave mining roams further from the entrance than surface work; the trail back up covers the distance.
global_ap_cave_radius = 96;
// Caves are explored area by area (16x8x16 blocks): an area with no dark floor left, or one explored for two
// minutes, is done and not returned to.
global_ap_cave_dwell = 2400;
global_ap_food = {
    'cooked_beef' -> 8, 'cooked_porkchop' -> 8, 'cooked_mutton' -> 6,
    'cooked_chicken' -> 6, 'cooked_salmon' -> 6, 'cooked_cod' -> 5,
    'cooked_rabbit' -> 5, 'bread' -> 5, 'baked_potato' -> 5,
    'golden_carrot' -> 6, 'carrot' -> 3, 'apple' -> 4, 'melon_slice' -> 2,
    'beetroot' -> 1, 'dried_kelp' -> 1, 'sweet_berries' -> 2, 'glow_berries' -> 2,
    'beef' -> 3, 'porkchop' -> 3, 'mutton' -> 2, 'rabbit' -> 3, 'cod' -> 2, 'salmon' -> 2,
    'potato' -> 1, 'tropical_fish' -> 1, 'cookie' -> 2, 'pumpkin_pie' -> 8, 'honey_bottle' -> 6,
    'mushroom_stew' -> 6, 'beetroot_soup' -> 6, 'rabbit_stew' -> 10,
    'rotten_flesh' -> 4, 'chicken' -> 2
};
global_ap_fallback_food = ['rotten_flesh', 'chicken'];
// Crop block -> [seed item, mature age]. Carrots and potatoes are both food and seed.
global_ap_crops = {
    'wheat' -> ['wheat_seeds', 7], 'carrots' -> ['carrot', 7],
    'potatoes' -> ['potato', 7], 'beetroots' -> ['beetroot_seeds', 3]
};
global_ap_seed_order = ['wheat_seeds', 'beetroot_seeds', 'potato', 'carrot'];
global_ap_mushrooms = ['brown_mushroom', 'red_mushroom', 'shelf_mushroom'];
// Pufferfish are poisonous; squid and dolphins are not food.
global_ap_fish = ['cod', 'salmon', 'tropical_fish'];
global_ap_food_extras = ['wheat', 'wheat_seeds', 'beetroot_seeds', 'bowl', ... global_ap_mushrooms];
global_ap_farm_limit = 12;
global_ap_scan_range = 128;
global_ap_trip_radius = 144;

_ap_require(condition, message) -> if(!condition, throw(message));
_ap_contains(items, item) -> items != null && (items ~ item) != null;
_ap_distance(a, b) -> reduce(a - b, _a + _ * _, 0);
_ap_horizontal_distance(a, b) -> (a:0 - b:0) ^ 2 + (a:2 - b:2) ^ 2;
_ap_cell(p) -> map(pos(p), floor(_));
_ap_center(cell) -> cell + [0.5, 0, 0.5];
_ap_angle(a) -> (a + 180) % 360 - 180;
_ap_angle_distance(a, b) -> abs(_ap_angle(a - b));
_ap_rotation(location) -> [_ap_angle(location:3), location:4];
_ap_near_angles(a, b, tolerance) -> a != null && b != null &&
    _ap_angle_distance(a:0, b:0) < tolerance && abs(a:1 - b:1) < tolerance;
_ap_same_angles(a, b) -> _ap_near_angles(a, b, 0.02);
_ap_quantize(angles) -> [_ap_angle(round(angles:0 / 5) * 5), max(-85, min(85, round(angles:1 / 5) * 5))];
_ap_look_angles(eye, target) -> (
    delta = target - eye;
    [-atan2(delta:0, delta:2), -atan2(delta:1, sqrt(delta:0 ^ 2 + delta:2 ^ 2))]
);
_ap_changed(before, after) -> before == null ||
    _ap_distance(slice(before, 0, 3), slice(after, 0, 3)) > 0.0001 ||
    _ap_angle_distance(before:3, after:3) > 0.001 || abs(before:4 - after:4) > 0.001;
_ap_manual_rotation(angles, expected, recent, now) ->
    !_ap_same_angles(angles, expected) &&
        first(recent, _:1 >= now && _ap_same_angles(angles, _:0)) == null;

_ap_new_state(p) -> {
    'enabled' -> true, 'opt_out' -> false, 'active' -> false, 'timeout' -> 10, 'focus' -> null,
    'last_activity' -> time(), 'sample' -> p ~ 'location', 'reason' -> 'waiting for inactivity',
    'dimension' -> p ~ 'dimension', 'anchor' -> _ap_cell(p), 'tree' -> null,
    'home' -> _ap_cell(p), 'pending_trees' -> [], 'searched' -> [], 'travel' -> null,
    'graph' -> {}, 'survey' -> null, 'candidates' -> [], 'path' -> [], 'goal' -> null,
    'operation' -> null, 'moving' -> false, 'expected' -> null, 'recent' -> [],
    'look_target' -> null, 'look_exact' -> false, 'camera_tick' -> -1, 'recovering' -> false,
    'recover_at' -> 0, 'recovery_message' -> '', 'reset_view' -> false,
    'blocked' -> {}, 'blocked_steps' -> {}, 'blocked_step' -> null,
    'ignored_items' -> {}, 'loot_started' -> {}, 'loot' -> null, 'loot_since' -> 0,
    'next_work' -> 0, 'attack_at' -> 0, 'defending' -> false, 'threats' -> [],
    'last_attacker' -> null, 'last_hurt' -> 0, 'stuck_pos' -> pos(p), 'stuck_since' -> time(),
    'table' -> null, 'table_owned' -> false, 'table_dimension' -> p ~ 'dimension', 'craft_screen' -> null,
    'furnace' -> null, 'furnace_owned' -> false, 'furnace_dimension' -> p ~ 'dimension', 'furnace_screen' -> null,
    'station_choices' -> [], 'borrowed_smelt' -> null, 'furnace_screen_pos' -> null,
    'need_fuel' -> false, 'next_light' -> 0,
    'terrain' -> null, 'ores' -> [], 'mining_route' -> [], 'mining_direction' -> [1, 0, 0],
    'excavated' -> {}, 'smelt_progress' -> null, 'mining_resource' -> null,
    'mining_target' -> null, 'mining_rejected' -> {},
    'jump_tick' -> -1, 'last_motion' -> null,
    'building_blocked' -> {}, 'navigation' -> _ap_new_navigation(p ~ 'dimension'),
    'forages' -> [], 'ignored_food' -> {}, 'hunt' -> null, 'hunt_since' -> 0, 'hunt_health' -> 0,
    'watched_screen' -> null, 'menu_busy' -> false, 'leaf_since' -> 0,
    'activity' -> 'Waiting for inactivity', 'focus_activity' -> false, 'hud' -> [],
    'tick_running' -> false, 'retry_at' -> 0, 'wait_message' -> '',
    'working_focus' -> false, 'wood_reason' -> 'Create tools', 'focus_idle_until' -> 0,
    'shores' -> {}, 'banks' -> {}, 'till_sites' -> null, 'farm_skip' -> {}, 'grass_budget' -> 24,
    'scan' -> null, 'last_scan' -> null, 'trip' -> null, 'fishing' -> null, 'fish_exhausted' -> {},
    'mine' -> null, 'chest_screen' -> null, 'chest_pos' -> null, 'unsealable' -> {}, 'seal_blocked' -> {},
    'reseal' -> [], 'cave_visited' -> [], 'escape_tried' -> {}, 'cave_frontier' -> {}, 'litter_skip' -> {},
    'carve_blocked' -> {}, 'heading' -> null, 'swim' -> null, 'swim_next' -> 0,
    'vein' -> {}, 'vein_tried' -> {}, 'ore_failures' -> {}, 'stair_cells' -> {}, 'stairs_traced' -> false,
    'blocking' -> false, 'cave_scan' -> null, 'cave_tried' -> {}, 'task_hint' -> null, 'shortcut_at' -> 0, 'toss' -> null, 'toss_wait' -> null, 'last_toss' -> null, 'sight_failures' -> {}, 'cave_goal' -> null, 'zone_ticks' -> {}, 'zone_seen' -> {}, 'combat_tick' -> -100, 'equip_tick' -> -1000,
    'chase_blocked' -> 0, 'chase_from' -> null, 'kill' -> null, 'pickaxe_pause' -> -1000, 'pickaxe_craft' -> false, 'threat_watch' -> {}
};

_ap_intent(message, focus) -> (
    global_ap:'activity' = message;
    global_ap:'focus_activity' = focus;
    // The kind of work in front of the colon ("Create tools", "Gather food", "Smelt"...) is the task shown on the HUD;
    // moving, recovering, fighting and lighting are steps of whatever task is under way.
    category = split(':', message):0;
    if(length(split(':', message)) > 1 &&
        !_ap_contains(['Navigate', 'Recover', 'Defend', 'Light', 'Workstation', 'Craft', 'Blocked', 'Loot'], category) &&
        (category ~ '^(Branch|Cave) mining$') == null,
        global_ap:'task_hint' = category)
);

_ap_trace_resource(p) -> 'navigation-' + (p ~ 'uuid');
_ap_history_resource(p) -> 'history-' + (p ~ 'uuid');

_ap_history_tick(entry) -> if(type(entry) == 'list', entry:0, entry:'tick');

_ap_round(values) -> map(values, round(_ * 100) / 100);

// One compact sample per tick; the full decision state only when it changes; every other event with its details.
_ap_history_add(event, record) -> (
    now = record:'tick';
    if(event == 'tick',
        put(global_ap_history, null, [now, ... _ap_round(record:'position'), if(record:'on_ground', 1, 0),
            ... _ap_round(record:'motion'), record:'operation', record:'terrain']);
        state = [record:'activity', record:'reason', record:'goal', record:'operation', record:'work_target',
            record:'mining_target', record:'terrain', record:'terrain_destination', record:'return_target',
            record:'defending', record:'recovering', record:'active'];
        if(state != global_ap_history_state,
            global_ap_history_state = state;
            put(global_ap_history, null, {'tick' -> now, 'kind' -> 'state', 'position' -> _ap_round(record:'position'),
                'activity' -> record:'activity', 'reason' -> record:'reason', 'goal' -> record:'goal',
                'waypoints' -> record:'waypoints', 'operation' -> record:'operation',
                'work_target' -> record:'work_target', 'mining_target' -> record:'mining_target',
                'mining_block' -> record:'mining_block', 'terrain' -> record:'terrain',
                'terrain_destination' -> record:'terrain_destination', 'return_target' -> record:'return_target',
                'defending' -> record:'defending', 'recovering' -> record:'recovering', 'active' -> record:'active'})
        )
    ,
        put(global_ap_history, null, {'tick' -> now, 'kind' -> 'event', 'event' -> event, 'details' -> record:'details',
            'position' -> _ap_round(record:'position'), 'activity' -> record:'activity'})
    );
    while(length(global_ap_history) > 0 && _ap_history_tick(global_ap_history:0) < now - global_ap_history_span,
        global_ap_history_span * 4, delete(global_ap_history, 0))
);

_ap_restore_trace(p) -> (
    saved = try(
        try(read_file(_ap_trace_resource(p), 'json'), 'json_read_error',
            logger('error', '[autoplay] Cannot read navigation log: ' + str(_)); null),
        'io_exception', logger('error', '[autoplay] Cannot read navigation log: ' + str(_)); null);
    if(saved == null, return());
    if(type(saved) != 'map' || saved:'schema' != 1 || saved:'player' != p ~ 'uuid' ||
        type(saved:'records') != 'list' || type(saved:'sequence') != 'number' ||
        saved:'sequence' < 0 || !all(saved:'records', type(_) == 'map'),
        logger('warn', '[autoplay] Ignoring an incompatible navigation log.');
        return()
    );
    records = saved:'records';
    global_ap_navigation_log = slice(records, max(0, length(records) - global_ap_navigation_log_limit), length(records));
    global_ap_navigation_sequence = saved:'sequence';
    // The history continues across reloads; game ticks keep counting, so old entries still age out.
    history = try(try(read_file(_ap_history_resource(p), 'json'), 'json_read_error', null), 'io_exception', null);
    if(type(history) == 'map' && history:'schema' == 1 && type(history:'entries') == 'list',
        global_ap_history = filter(history:'entries', (type(_) == 'list' && length(_) > 0) || type(_) == 'map'))
);

_ap_flush_trace(p) -> (
    if(length(global_ap_navigation_log) == 0, return(false));
    global_ap_navigation_last_write = tick_time();
    result = try([write_file(_ap_trace_resource(p), 'json', {
        'schema' -> 1, 'player' -> p ~ 'uuid', 'dimension' -> p ~ 'dimension',
        'sequence' -> global_ap_navigation_sequence, 'records' -> global_ap_navigation_log
    }), null], 'io_exception', [false, str(_)]);
    if(!result:0,
        logger('error', '[autoplay] Cannot write navigation log ' + _ap_trace_resource(p) + ': ' +
            if(result:1 == null, 'write returned ' + str(result:0), result:1))
    );
    history = try([write_file(_ap_history_resource(p), 'json', {
        'schema' -> 1, 'player' -> p ~ 'uuid', 'span_ticks' -> global_ap_history_span,
        'sample_fields' -> ['tick', 'x', 'y', 'z', 'on_ground', 'motion_x', 'motion_y', 'motion_z', 'operation', 'terrain'],
        'entries' -> global_ap_history
    }), null], 'io_exception', [false, str(_)]);
    if(!history:0, logger('error', '[autoplay] Cannot write history ' + _ap_history_resource(p) + ': ' + str(history:1)));
    bool(result:0)
);

// Keep recent decisions as well as positions; a steady movement goal can hide a changing work target.
_ap_trace(p, event, details) -> (
    if(global_ap == null || p == null || p ~ 'removed', return());
    global_ap_navigation_sequence += 1;
    op = global_ap:'operation';
    mine = global_ap:'mining_target';
    terrain = global_ap:'terrain';
    record = {
        'sequence' -> global_ap_navigation_sequence, 'tick' -> tick_time(), 'time_ms' -> time(),
        'event' -> event, 'details' -> details, 'dimension' -> p ~ 'dimension',
        'position' -> pos(p), 'motion' -> p ~ 'motion', 'requested_motion' -> global_ap:'last_motion',
        'on_ground' -> p ~ 'on_ground', 'input' -> p ~ 'input',
        'step_height' -> query(p, 'attribute', 'step_height'),
        'jump_requested' -> global_ap:'jump_tick' == tick_time(),
        'goal' -> global_ap:'goal',
        'waypoints' -> slice(global_ap:'path', 0, min(4, length(global_ap:'path'))),
        'path_length' -> length(global_ap:'path'), 'activity' -> global_ap:'activity',
        'reason' -> global_ap:'reason', 'defending' -> global_ap:'defending',
        'stuck_ms' -> if(global_ap:'moving', time() - global_ap:'stuck_since', 0),
        'operation' -> if(op != null, op:'kind', null),
        'work_target' -> if(op != null, op:'target', null),
        'work_parent' -> if(op != null && op:'resume' != null, op:'resume':'target', null),
        'aim_point' -> if(op != null, op:'aim', null),
        'mining_target' -> if(mine != null, mine:'pos', null),
        'mining_block' -> if(mine != null, mine:'block', null),
        'mining_resource' -> global_ap:'mining_resource',
        'return_target' -> if(length(global_ap:'mining_route') > 0,
            global_ap:'mining_route':(length(global_ap:'mining_route') - 1), null),
        'terrain' -> if(terrain != null, terrain:'kind', null),
        'terrain_destination' -> if(terrain != null, terrain:'destination', null),
        'terrain_phase' -> if(terrain != null, terrain:'phase', null),
        'building_plan' -> if(terrain != null, terrain:'placement', null),
        'expected_angles' -> global_ap:'expected', 'look_target' -> global_ap:'look_target',
        'food_trip' -> if(global_ap:'trip' != null, global_ap:'trip':'phase', null),
        'terrain_scan' -> if(global_ap:'scan' != null, global_ap:'scan':'phase', null),
        'active' -> global_ap:'active', 'recovering' -> global_ap:'recovering'
    };
    put(global_ap_navigation_log, null, copy(record));
    if(length(global_ap_navigation_log) > global_ap_navigation_log_limit, delete(global_ap_navigation_log, 0));
    _ap_history_add(event, record);
    if(tick_time() - global_ap_navigation_last_write >= 100, _ap_flush_trace(p))
);

_ap_wood_intent(message) -> _ap_intent(global_ap:'wood_reason' + ': ' + message, global_ap:'working_focus');

_ap_hud_rows(activity, focus, selected_focus) -> [
    if(selected_focus == 'wood', ['lb', 'Focus: Collect wood'], selected_focus == 'caving', ['lb', 'Focus: Cave mining'],
        selected_focus == 'branch', ['lb', 'Focus: Branch mining'], ['t', 'Autoplay: essentials first']),
    ['w', 'Task: ' + _ap_task_label()],
    [if(focus, 'lb', 't'), activity],
    ['t', 'Move or look to resume | /autoplay stop']
];

// What the player is doing within its focus, between the focus itself and the immediate step on the line below.
// Mining shows its phase; otherwise the planner's purpose, or the last concrete kind of work, so a short walk,
// a recovery or a fight does not blank it out.
_ap_task_label() -> (
    mine = global_ap:'mine';
    reason = global_ap:'reason';
    if(_ap_mining_focus() && mine != null && mine:'phase' != 'prepare',
        phase = mine:'phase';
        return(if(phase == 'descend', if(mine:'style' == 'caving', 'getting down to a cave',
                'digging a staircase to y=' + _ap_branch_level()),
            phase == 'mine', if(mine:'style' == 'caving', 'exploring caves and mining ores', 'digging branch tunnels'),
            phase == 'ascend', 'climbing out to ' + if(mine:'reason' == 'deliver', 'store spoils',
                mine:'reason' == 'resupply', 'restock', mine:'reason' == 'finished', 'finish', 'get ready'),
            phase == 'deliver', 'storing spoils in the chest',
            phase == 'return', 'going back down to the mine',
            phase == 'done', 'mining finished', phase))
    );
    if(type(reason) == 'string' && reason != '' &&
        !_ap_contains(['blocked', 'recovering', 'replanning', 'preparing essentials'], reason) &&
        (reason ~ '^Control returned') == null,
        return(reason));
    if(global_ap:'task_hint' != null, lower(global_ap:'task_hint'), 'deciding what to do next')
);

_ap_hud_shapes(p, rows) -> (
    yaw = p ~ 'yaw';
    pitch = p ~ 'pitch';
    up = [-sin(yaw) * sin(pitch), cos(pitch), cos(yaw) * sin(pitch)];
    anchor = [0, p ~ 'eye_height', 0] + (p ~ 'look') * 2.4 + up * 0.55;
    map(rows, {
        'pos' -> anchor - up * (0.15 * _i),
        'follow' -> p, 'snap' -> 'xyz', 'player' -> p,
        'text' -> 'autoplay_hud_' + _i,
        'value' -> format(_:0 + ' ' + _:1),
        'size' -> 4, 'align' -> 'center', 'facing' -> 'camera',
        'color' -> 0xffffffff, 'fill' -> 0x000000b0, 'seethrough' -> true
    })
);

_ap_hud_clear(p) -> (
    if(length(global_ap:'hud') > 0,
        draw_shape(map(global_ap:'hud', ['label', 0, _]));
        global_ap:'hud' = []
    );
    if(p != null && (str(p ~ 'client_brand') ~ 'carpet') == null,
        display_title(p, 'actionbar', '')
    )
);

_ap_hud(p) -> (
    if(!global_ap:'active', return());
    rows = _ap_hud_rows(global_ap:'activity', global_ap:'focus_activity', global_ap:'focus');
    if((str(p ~ 'client_brand') ~ 'carpet') == null,
        if(tick_time() % 10 == 0,
            display_title(p, 'actionbar', format(rows:0:0 + ' ' + rows:0:1 + ' | ', rows:1:0 + ' ' + rows:1:1 + ' | ',
                rows:2:0 + ' ' + rows:2:1))
        );
        return()
    );
    if(tick_time() % 2 != 0 && length(global_ap:'hud') > 0, return());
    shapes = _ap_hud_shapes(p, rows);
    batch = map(global_ap:'hud', ['label', 0, _]);
    for(shapes, put(batch, null, ['label', 6, _]));
    draw_shape(batch);
    global_ap:'hud' = shapes
);

_ap_init(p) -> (
    if(global_ap != null, return(global_ap));
    global_ap = _ap_new_state(p);
    tag = load_app_data();
    if(tag != null,
        saved = parse_nbt(tag):(p ~ 'uuid');
        if(saved != null,
            _ap_require(type(saved) == 'map' && saved:'timeout' >= 5 && saved:'timeout' <= 3600,
                'Invalid saved autoplay settings.');
            global_ap:'timeout' = saved:'timeout';
            global_ap:'opt_out' = bool(saved:'opt_out');
            global_ap:'enabled' = !global_ap:'opt_out';
            if(_ap_contains(['wood', 'caving', 'branch'], saved:'focus'), global_ap:'focus' = saved:'focus');
            if(type(saved:'mine') == 'map' && _ap_contains(['caving', 'branch'], saved:'mine':'style'),
                global_ap:'mine' = saved:'mine';
                if(type(saved:'mine':'vein') == 'list',
                    for(saved:'mine':'vein', if(_ap_valid_cell(_), put(get(global_ap, 'vein'), _, true))))
            );
            if(global_ap:'opt_out', global_ap:'reason' = 'disabled by /autoplay stop');
            if(has(saved, 'tree'), global_ap:'tree' = saved:'tree');
            if(has(saved, 'pending_trees'), global_ap:'pending_trees' = saved:'pending_trees');
            for(['table', 'table_owned', 'table_dimension', 'furnace', 'furnace_owned', 'furnace_dimension'],
                if(has(saved, _), put(global_ap, _, saved:_))
            );
            for(['table', 'furnace'],
                _ap_require(global_ap:_ == null || (type(global_ap:_) == 'list' && length(global_ap:_) == 3),
                    'Invalid saved workstation position.')
            );
            if(has(saved, 'borrowed_smelt'),
                job = saved:'borrowed_smelt';
                _ap_require(type(job) == 'map' && _ap_valid_cell(job:'pos') && type(job:'dimension') == 'string' &&
                    type(job:'input') == 'string' && _ap_smelt_result(job:'input') != null, 'Invalid saved furnace batch.');
                global_ap:'borrowed_smelt' = job
            );
            if(has(saved, 'mining_route') && saved:'mining_dimension' == p ~ 'dimension',
                _ap_require(type(saved:'mining_route') == 'list' && type(saved:'home') == 'list' &&
                    length(saved:'home') == 3 && all(saved:'mining_route', type(_) == 'list' && length(_) == 3),
                    'Invalid saved mining route.');
                global_ap:'mining_route' = saved:'mining_route';
                if(has(saved, 'excavated'),
                    _ap_require(type(saved:'excavated') == 'list' && all(saved:'excavated', _ap_valid_cell(_)),
                        'Invalid saved mining landings.');
                    for(saved:'excavated', put(get(global_ap, 'excavated'), _, true))
                ,
                    // Older saves only recorded the bases of steps on the active return route.
                    route = saved:'mining_route';
                    for(range(1, length(route)),
                        base = route:(_ - 1);
                        step = route:_;
                        if(step:1 == base:1 - 1 && _ap_horizontal_distance(base, step) <= 1,
                            put(get(global_ap, 'excavated'), step, true))
                    )
                );
                global_ap:'home' = saved:'home'
            );
            if(has(saved, 'navigation'),
                navigation = _ap_restore_navigation(saved:'navigation');
                if(navigation:'dimension' == p ~ 'dimension', global_ap:'navigation' = navigation)
            )
        )
    );
    _ap_restore_trace(p);
    _ap_trace(p, 'loaded', null);
    global_ap
);

_ap_save(p) -> (
    tag = load_app_data();
    data = if(tag == null, {}, parse_nbt(tag));
    entry = {
        'timeout' -> global_ap:'timeout', 'opt_out' -> global_ap:'opt_out',
        'pending_trees' -> global_ap:'pending_trees'
    };
    if(global_ap:'focus' != null, entry:'focus' = global_ap:'focus');
    if(global_ap:'tree' != null, entry:'tree' = global_ap:'tree');
    if(global_ap:'mine' != null, entry:'mine' = global_ap:'mine');
    if(global_ap:'borrowed_smelt' != null, entry:'borrowed_smelt' = global_ap:'borrowed_smelt');
    for(['table', 'table_owned', 'table_dimension', 'furnace', 'furnace_owned', 'furnace_dimension'],
        if(global_ap:_ != null, put(entry, _, global_ap:_))
    );
    entry:'mining_route' = global_ap:'mining_route';
    entry:'excavated' = keys(global_ap:'excavated');
    entry:'mining_dimension' = p ~ 'dimension';
    entry:'home' = global_ap:'home';
    entry:'navigation' = _ap_store_navigation(global_ap:'navigation');
    put(data, p ~ 'uuid', entry);
    _ap_require(store_app_data(encode_nbt(data)), 'Could not save autoplay settings, workstations and mining progress.')
);

_ap_command(p, action) -> (
    result = run('player ' + (p ~ 'command_name') + ' ' + action);
    // Commands issued from a command callback may be queued; the tick driver checks their effects.
    if(result != null,
        _ap_require(result:2 == null && result:0 > 0,
            '/player ' + action + ' failed: ' + str(result))
    );
    result
);

_ap_mark_activity(p) -> (
    if(global_ap == null, return());
    global_ap:'last_activity' = time();
    global_ap:'sample' = p ~ 'location'
);

_ap_halt(p) -> (
    if(global_ap:'moving',
        velocity = p ~ 'motion';
        global_ap:'last_motion' = [0, velocity:1, 0];
        modify(p, 'motion', global_ap:'last_motion');
        global_ap:'moving' = false;
        global_ap:'look_target' = null
    )
);

_ap_abort(p) -> (
    _ap_record_placement(p);
    if(global_ap:'operation' != null || global_ap:'hunt' != null || global_ap:'blocking', _ap_command(p, 'stop'));
    global_ap:'blocking' = false;
    global_ap:'operation' = null;
    global_ap:'hunt' = null;
    global_ap:'travel' = null;
    global_ap:'look_target' = null;
    global_ap:'path' = [];
    global_ap:'goal' = null;
    global_ap:'terrain' = null;
    global_ap:'mining_resource' = null;
    global_ap:'mining_target' = null;
    global_ap:'scan' = null;
    _ap_halt(p)
);

_ap_release(p, reason, disable) -> (
    _ap_record_placement(p);
    was_active = global_ap:'active';
    trace_details = {'reason' -> reason, 'previous_goal' -> global_ap:'goal'};
    global_ap:'active' = false;
    if(disable, global_ap:'enabled' = false);
    global_ap:'reason' = reason;
    global_ap:'operation' = null;
    global_ap:'path' = [];
    global_ap:'goal' = null;
    global_ap:'terrain' = null;
    global_ap:'mining_resource' = null;
    global_ap:'mining_target' = null;
    global_ap:'defending' = false;
    global_ap:'hunt' = null;
    global_ap:'travel' = null;
    global_ap:'scan' = null;
    global_ap:'swim' = null;
    global_ap:'look_target' = null;
    global_ap:'recovering' = false;
    global_ap:'reset_view' = false;
    if(p != null && !p ~ 'removed',
        if(was_active,
            _ap_command(p, 'stop');
            _ap_halt(p);
            print(p, '[autoplay] ' + reason)
        );
        if(was_active || length(global_ap:'hud') > 0, _ap_hud_clear(p));
        _ap_mark_activity(p);
        if(was_active, _ap_trace(p, 'released', trace_details); _ap_flush_trace(p))
    )
);

_ap_recover(p, message) -> (
    if(!global_ap:'active' || !global_ap:'enabled', return());
    if(!global_ap:'recovering' || global_ap:'recovery_message' != message,
        trace_details = {'reason' -> message, 'previous_goal' -> global_ap:'goal',
            'mining_target' -> if(global_ap:'mining_target' != null, global_ap:'mining_target':'pos', null)};
        if(global_ap:'terrain' != null && _ap_contains(['build', 'descend'], global_ap:'terrain':'kind'),
            put(get(global_ap, 'building_blocked'), global_ap:'terrain':'destination', tick_time() + 400)
        );
        logger('warn', '[autoplay] Recovering: ' + message);
        global_ap:'recover_at' = time() + 1000;
        global_ap:'recovery_message' = message;
        global_ap:'recovering' = true;
        global_ap:'menu_busy' = false;
        global_ap:'defending' = false;
        _ap_abort(p);
        _ap_command(p, 'stop');
        _ap_trace(p, 'recover', trace_details);
        _ap_flush_trace(p)
    );
    global_ap:'reason' = 'recovering';
    _ap_intent('Recover: ' + message, false)
);

_ap_recovery_tick(p) -> (
    if(!global_ap:'recovering', return(false));
    _ap_intent('Recover: ' + global_ap:'recovery_message', false);
    if(time() < global_ap:'recover_at', return(true));
    if(!p ~ 'on_ground',
        _ap_intent('Recover: waiting for safe footing', false);
        return(true)
    );
    if(!_ap_walkable(_ap_cell(p)),
        exits = _ap_neighbors(_ap_cell(p));
        if(length(exits) > 0,
            _ap_intent('Recover: moving to safe footing', false);
            _ap_walk_step(p, sort_key(exits, _ap_distance(_ap_center(_), pos(p))):0)
        ,
            if(_ap_try_escape(p), return(true));
            _ap_intent('Recover: waiting for a safe exit', false)
        );
        return(true)
    );
    if(global_ap:'blocked_step' != null && _ap_side_step(p), return(true));
    _ap_halt(p);
    _ap_close_crafting();
    _ap_close_furnace();
    _ap_save(p);
    _ap_survey_start(p);
    global_ap:'recovering' = false;
    global_ap:'blocked_step' = null;
    global_ap:'next_work' = tick_time();
    global_ap:'reason' = 'replanning';
    _ap_intent('Recover: replanning from the current position', false);
    true
);

_ap_menu(s, p, action, data) -> (
    if(global_ap == null || global_ap:'menu_busy' ||
        _ap_contains(['slot_update', 'data_update'], action), return());
    op = global_ap:'operation';
    if(action == 'close',
        if(op != null && _ap_contains(['open', 'open_furnace', 'open_chest'], op:'kind'), return());
        if(global_ap:'active',
            if(s == global_ap:'craft_screen',
                global_ap:'craft_screen' = null;
                _ap_recover(p, 'crafting menu closed')
            , s == global_ap:'furnace_screen',
                global_ap:'furnace_screen' = null;
                _ap_recover(p, 'furnace menu closed')
            , s == global_ap:'chest_screen',
                global_ap:'chest_screen' = null;
                _ap_recover(p, 'chest menu closed')
            )
        ,
            _ap_mark_activity(p)
        );
        return()
    );
    if(global_ap:'active', _ap_release(p, 'Control returned: inventory input.', false));
    _ap_mark_activity(p);
    null
);

_ap_watch_menu(p) -> (
    s = current_screen(p);
    if(s != global_ap:'watched_screen',
        screen_callback(s, '_ap_menu');
        global_ap:'watched_screen' = s
    );
    s
);

_ap_menu_action(s, action, data) -> (
    global_ap:'menu_busy' = true;
    result = screen_action(s, action, data);
    global_ap:'menu_busy' = false;
    _ap_require(result:'status' == 'processed',
        'Inventory action ' + action + ': ' + str(result));
    result
);

_ap_slot(s, inventory_slot) -> (
    slot = first(screen_property(s, 'slots'),
        _:'player_inventory' && _:'inventory_slot' == inventory_slot);
    _ap_require(slot != null, 'Player inventory slot is not available in this menu.');
    slot:'index'
);

_ap_inventory(p) -> slice(inventory_get(p), 0, 36);
_ap_count(p, item) -> reduce(_ap_inventory(p), _a + if(_ != null && _:0 == item, _:1, 0), 0);
_ap_find(p, predicate) -> (
    stacks = _ap_inventory(p);
    first(range(36), call(predicate, stacks:_))
);

_ap_equip(p, slot) -> (
    _ap_require(slot != null, 'No suitable item or empty inventory slot is available.');
    if(slot >= 9,
        s = current_screen(p);
        _ap_require(screen_property(s, 'cursor') == null, 'The inventory cursor is occupied.');
        _ap_menu_action(s, 'swap', {'slot' -> _ap_slot(s, slot), 'button' -> 0});
        slot = 0
    );
    if(p ~ 'selected_slot' != slot, _ap_command(p, 'hotbar ' + (slot + 1)));
    slot
);

_ap_tool_material(stack, kind) -> if(stack == null, null, first(keys(global_ap_tools), stack:0 == _ + '_' + kind));

_ap_item_uses(stack, default_max) -> (
    components = parse_nbt(stack:2):'components';
    if(components == null, components = {});
    damage = if(has(components, 'minecraft:damage'), components:'minecraft:damage', 0);
    maximum = if(has(components, 'minecraft:max_damage'), components:'minecraft:max_damage', default_max);
    maximum - damage
);

_ap_tool_uses(stack, material) -> _ap_item_uses(stack, global_ap_tools:material:1);

// A shield with uses left; it goes in the off hand, where it blocks while the sword stays in the main hand.
_ap_shield_ok(stack) -> stack != null && stack:0 == 'shield' && _ap_item_uses(stack, 336) > 8;
_ap_has_shield(p) -> _ap_shield_ok(inventory_get(p, 40)) || first(_ap_inventory(p), _ap_shield_ok(_)) != null;

_ap_equip_shield(p) -> (
    if(_ap_shield_ok(inventory_get(p, 40)), return(false));
    slot = _ap_find(p, _(stack) -> _ap_shield_ok(stack));
    if(slot == null, return(false));
    _ap_close_crafting();
    _ap_close_furnace();
    s = current_screen(p);
    _ap_require(screen_property(s, 'cursor') == null, 'The inventory cursor is occupied.');
    // Swapping with the off hand puts whatever it held back into the shield's slot.
    _ap_menu_action(s, 'swap', {'slot' -> _ap_slot(s, slot), 'button' -> 40});
    _ap_require(_ap_shield_ok(inventory_get(p, 40)), 'The shield could not be moved to the off hand.');
    _ap_intent('Upgrade equipment: equipping a shield', false);
    _ap_trace(p, 'shield_equipped', null);
    true
);

// Raises the off-hand shield with the weapon in the main hand, so using it never eats or places something.
// Blocking is skipped while the cursor rests on a chest, door or workstation, which using would open.
_ap_shield_up(p) -> (
    if(!_ap_shield_ok(inventory_get(p, 40)), return(false));
    hit = query(p, 'trace', 4.5, 'blocks');
    if(hit != null && _ap_interactive(pos(hit)), _ap_shield_down(p); return(false));
    if(global_ap:'blocking', return(true));
    weapon = _ap_tool(p, 'sword');
    if(weapon == null, weapon = _ap_tool(p, 'axe'));
    if(weapon == null, weapon = _ap_find(p, _(stack) -> stack == null));
    if(weapon == null, return(false));
    _ap_equip(p, weapon);
    _ap_command(p, 'use continuous');
    global_ap:'blocking' = true;
    true
);

_ap_shield_down(p) -> (
    if(!global_ap:'blocking', return());
    _ap_command(p, 'stop');
    global_ap:'blocking' = false
);

// A worn pickaxe that can harvest precious ores is no longer used for ordinary digging, so its last uses
// go to diamonds, gold, redstone or emerald rather than stone.
_ap_tool_score(stack, kind) -> (
    material = _ap_tool_material(stack, kind);
    if(material == null, return(-1));
    rank = global_ap_tools:material:0;
    if(_ap_tool_uses(stack, material) <= if(kind == 'pickaxe' && rank >= 4, global_ap_pick_reserve, 8), -1, rank)
);

_ap_reserved_pick(stack) -> (
    material = _ap_tool_material(stack, 'pickaxe');
    material != null && global_ap_tools:material:0 >= 4 && _ap_tool_score(stack, 'pickaxe') < 0
);

// The best ore level any carried pickaxe can still harvest, counting a set-aside worn one.
_ap_harvest_rank(p) -> max([-1, ... map(_ap_inventory(p),
    if(_ap_tool_score(_, 'pickaxe') >= 0 || _ap_reserved_pick(_), global_ap_tools:(_ap_tool_material(_, 'pickaxe')):0, -1))]);

// The working pickaxe digs whatever it can harvest; a set-aside one only what nothing else carried can.
_ap_pick_for(p, cell) -> (
    level = _ap_dig_level(cell);
    stacks = _ap_inventory(p);
    work = _ap_tool(p, 'pickaxe');
    if(work != null && (level == null || _ap_tool_score(stacks:work, 'pickaxe') >= level), return(work));
    reserved = filter(range(36), _ap_reserved_pick(stacks:_) &&
        (level == null || global_ap_tools:(_ap_tool_material(stacks:_, 'pickaxe')):0 >= level));
    if(length(reserved) == 0, work,
        sort_key(reserved, global_ap_tools:(_ap_tool_material(stacks:_, 'pickaxe')):0):0)
);

// An ore no carried pickaxe can harvest would drop nothing, so it is left for a better pickaxe;
// only a lost miner digging its way to the surface may break it.
_ap_ore_kept(p, cell) -> loaded(cell) && has(global_ap_ores, str(block(cell))) &&
    (level = _ap_dig_level(cell); level != null && level > _ap_harvest_rank(p)) &&
    !(global_ap:'mine' != null && global_ap:'mine':'lost');

_ap_tool(p, kind) -> (
    stacks = _ap_inventory(p);
    slots = filter(range(36), _ap_tool_score(stacks:_, kind) >= 0);
    if(length(slots) == 0, null, sort_key(slots, -_ap_tool_score(stacks:_, kind)):0)
);

_ap_missing_tools(p) -> filter(global_ap_equipment, _ap_tool(p, _) == null);
_ap_tool_rank(p, kind) -> (
    slot = _ap_tool(p, kind);
    if(slot == null, -1, _ap_tool_score(_ap_inventory(p):slot, kind))
);
_ap_armor_score(stack, kind) -> (
    if(stack == null, return(-1));
    material = first([... keys(global_ap_tools), 'leather', 'chainmail'], stack:0 == _ + '_' + kind);
    if(material == null, -1, material == 'leather', 0, material == 'chainmail', 3,
        global_ap_tools:material:0)
);
_ap_equipped_armor_score(p, kind) -> (
    stack = inventory_get(p, global_ap_armor:kind:0);
    score = _ap_armor_score(stack, kind);
    // Leave utility equipment such as elytra and player-selected headgear alone.
    if(stack != null && score < 0, 99, score)
);
_ap_equip_armor(p) -> (
    stacks = _ap_inventory(p);
    for(keys(global_ap_armor),
        kind = _;
        equipped = inventory_get(p, global_ap_armor:kind:0);
        slots = filter(range(36), _ap_armor_score(stacks:_, kind) > _ap_equipped_armor_score(p, kind));
        if(length(slots) == 0, continue());
        if(equipped != null && length(filter(stacks, _ == null)) == 0,
            _ap_blocked('Blocked: free an inventory slot before replacing armor.');
            return(true)
        );
        slot = sort_key(slots, -_ap_armor_score(stacks:_, kind)):0;
        _ap_close_crafting();
        _ap_close_furnace();
        s = current_screen(p);
        if(equipped != null,
            _ap_menu_action(s, 'quick_move', {'slot' -> _ap_slot(s, global_ap_armor:kind:0)});
            _ap_require(inventory_get(p, global_ap_armor:kind:0) == null, 'The equipped armor could not be removed.')
        );
        _ap_menu_action(s, 'quick_move', {'slot' -> _ap_slot(s, slot)});
        _ap_require(_ap_armor_score(inventory_get(p, global_ap_armor:kind:0), kind) >
            _ap_armor_score(equipped, kind), 'Armor could not be equipped.');
        _ap_intent('Upgrade equipment: equipping ' + kind, false);
        return(true)
    );
    false
);
_ap_nearby_station(name) -> (
    if(global_ap:'navigation':'dimension' != current_dimension(), return(null));
    job = global_ap:'borrowed_smelt';
    first(global_ap:'station_choices',
        global_ap:'navigation':'workstations':_ == name && loaded(_) && str(block(_)) == name &&
            (name != 'furnace' || inventory_get(_) == [null, null, null] ||
                (job != null && job:'pos' == _ && job:'dimension' == current_dimension())))
);

_ap_has_station(p, name, owned) -> global_ap:owned || _ap_count(p, name) > 0 || _ap_nearby_station(name) != null;

_ap_next_craft(p) -> (
    if(_ap_pick_rank(p) < 2,
        if(_ap_count(p, 'iron_ingot') >= 3, return('iron_pickaxe'));
        if(_ap_count(p, 'copper_ingot') >= 3, return('copper_pickaxe'));
        if(_ap_pick_rank(p) >= 1 || _ap_resource_count(p, 'stone') >= 3, return('stone_pickaxe'));
        return('wooden_pickaxe')
    );
    if(!_ap_has_station(p, 'furnace', 'furnace_owned'), return('furnace'));
    for(global_ap_equipment,
        kind = _;
        if(_ap_tool_rank(p, kind) < 2,
            material = first(['iron', 'copper'], _ap_count(p, _ + '_ingot') >= if(kind == 'sword', 2, 3));
            return(if(material == null, 'stone', material) + '_' + kind)
        )
    );
    // A shield comes before any metal upgrade: it blocks arrows, so skeletons can be fought instead of fled.
    if(!_ap_has_shield(p) && _ap_count(p, 'iron_ingot') >= 1, return('shield'));
    if(!_ap_has_station(p, 'crafting_table', 'table_owned'), return('crafting_table'));
    for(['iron', 'copper'],
        material = _;
        rank = global_ap_tools:material:0;
        ingots = _ap_count(p, material + '_ingot');
        for(global_ap_equipment,
            if(_ap_tool_rank(p, _) < rank && ingots >= if(_ == 'sword', 2, 3), return(material + '_' + _))
        );
        for(keys(global_ap_armor),
            kind = _;
            best = max(_ap_equipped_armor_score(p, kind), max(map(_ap_inventory(p), _ap_armor_score(_, kind))));
            if(best < rank && ingots >= global_ap_armor:kind:1, return(material + '_' + kind))
        )
    );
    _ap_supply_craft(p)
);
// Food and farming crafts come after equipment; bowls, bread and hoes need a crafting table.
_ap_supply_craft(p) -> (
    // A mining food reserve only counts wheat once it is baked.
    if(_ap_count(p, 'wheat') >= 3 && (_ap_food_short(p) ||
        (_ap_mining_focus() && _ap_meal_count(p) < global_ap_mine_meals)), return('bread'));
    if(!_ap_food_short(p), return(null));
    if(_ap_mushroom_count(p) >= 2 && _ap_count(p, 'bowl') == 0, return('bowl'));
    if(_ap_tool(p, 'hoe') == null && _ap_till_wanted(p),
        return(if(_ap_resource_count(p, 'stone') >= 2, 'stone_hoe', 'wooden_hoe')));
    null
);
_ap_mushroom_count(p) -> reduce(global_ap_mushrooms, _a + _ap_count(p, _), 0);
_ap_food_item(item) -> has(global_ap_food, item) || _ap_contains(global_ap_food_extras, item);
_ap_equipment_ready(p) -> all(global_ap_equipment, _ap_tool_rank(p, _) >= 2) &&
    _ap_has_station(p, 'crafting_table', 'table_owned') && _ap_has_station(p, 'furnace', 'furnace_owned');
_ap_food_points(p) -> reduce(_ap_inventory(p),
    _a + if(_ != null && has(global_ap_food, _:0), _:1 * global_ap_food:(_:0), 0), 0);
_ap_meal_count(p) -> reduce(global_ap_meals, _a + _ap_count(p, _), 0);
// Mining needs proper meals (cooked meat, fish or bread); raw meat and wheat on hand already count as on the way.
_ap_food_short(p) -> if(_ap_mining_focus(),
    _ap_meal_count(p) + reduce(global_ap_raw_meals, _a + _ap_count(p, _), 0) + floor(_ap_count(p, 'wheat') / 3) <
        global_ap_mine_meals,
    _ap_food_points(p) < global_ap_food_reserve);
_ap_basics_ready(p) -> _ap_equipment_ready(p) && _ap_food_points(p) >= global_ap_food_reserve &&
    _ap_count(p, 'torch') >= global_ap_torch_reserve &&
    _ap_next_craft(p) == null && _ap_smelt_choice(p) == null && _ap_known_metal(p) == null &&
    !global_ap:'table_owned' && !global_ap:'furnace_owned' && global_ap:'borrowed_smelt' == null &&
    length(global_ap:'mining_route') == 0 && global_ap:'trip' == null;

_ap_set_angles(p, angles) -> (
    angles = _ap_quantize(angles);
    global_ap:'look_exact' = false;
    global_ap:'look_target' = angles;
    _ap_near_angles(angles, global_ap:'expected', 0.1) && _ap_near_angles(angles, _ap_rotation(p ~ 'location'), 0.1)
);

// Do not overshoot the final correction for a narrow exposed surface.
_ap_turn_delta(delta, limit, rate) ->
    if(delta < 0, -1, 1) * min(abs(delta), limit, max(0.05, abs(delta) * rate));

_ap_turn_camera(p) -> (
    if(!global_ap:'active' || global_ap:'look_target' == null || global_ap:'camera_tick' == tick_time(), return());
    global_ap:'camera_tick' = tick_time();
    current = global_ap:'expected';
    target = global_ap:'look_target';
    tolerance = if(global_ap:'look_exact', 0.0001, 0.02);
    if(_ap_near_angles(current, target, if(global_ap:'look_exact', tolerance, 0.1)) &&
        _ap_near_angles(current, _ap_rotation(p ~ 'location'), tolerance), return());
    // In a fight the view snaps onto the target like a player's flick, covering most of the remaining turn each
    // tick; walking and work keep the slow, steady turns.
    combat = global_ap:'combat_tick' >= tick_time() - 1;
    limit = if(combat, 45, global_ap:'moving', 3, 6);
    rate = if(combat, 0.6, 0.15);
    pitch_limit = if(global_ap:'look_exact', 90, 85);
    angles = [
        _ap_angle(current:0 + _ap_turn_delta(_ap_angle(target:0 - current:0), limit, rate)),
        max(-pitch_limit, min(pitch_limit, current:1 + _ap_turn_delta(target:1 - current:1, limit, rate)))
    ];
    if(_ap_near_angles(angles, current, tolerance) &&
        _ap_near_angles(angles, _ap_rotation(p ~ 'location'), tolerance), return());
    grace = min(2000, max(500, 3 * (p ~ 'ping') + 200));
    if(!_ap_same_angles(angles, current), put(get(global_ap, 'recent'), null, [current, time() + grace]));
    global_ap:'recent' = filter(global_ap:'recent', _:1 >= time());
    direction = [-sin(angles:0) * cos(angles:1), -sin(angles:1), cos(angles:0) * cos(angles:1)];
    // A distant look-at point avoids teleports and angle drift from client-side position prediction.
    point = pos(p) + [0, p ~ 'eye_height', 0] + direction * 1000000;
    result = _ap_command(p, str('look at %.6f %.6f %.6f', point:0, point:1, point:2));
    global_ap:'expected' = if(result == null, angles, _ap_rotation(p ~ 'location'))
);

_ap_aim(p, target) -> _ap_set_angles(p, _ap_look_angles(pos(p) + [0, p ~ 'eye_height', 0], target));

// Combat aim, set every tick of a fight or hunt: at the visible point found on the target pulled toward its body,
// or at its body, led by its movement so a running mob stays under the crosshair. The camera turns at combat speed
// while this is set.
_ap_combat_aim(p, target, point) -> (
    center = pos(target) + [0, (target ~ 'height') * 0.55, 0];
    point = if(point == null, center, point * 0.7 + center * 0.3);
    motion = target ~ 'motion';
    point = point + [motion:0, 0, motion:2];
    global_ap:'combat_tick' = tick_time();
    // The drops of a kill fall where the target was last seen.
    if(global_ap:'kill' != null && global_ap:'kill':'entity' == target, put(get(global_ap, 'kill'), 'pos', pos(target)));
    global_ap:'look_exact' = true;
    global_ap:'look_target' = _ap_look_angles(pos(p) + [0, p ~ 'eye_height', 0], point)
);

// Ticks until the held weapon swings at full strength again, from its attack speed: 13 for a sword, about 20 to 25
// for an axe, 5 bare-handed.
_ap_attack_delay(p) -> (
    speed = query(p, 'attribute', 'attack_speed');
    if(speed == null || speed <= 0, 13, ceil(20 / speed))
);

// A full-strength swing at the target once the weapon has recharged and the crosshair is on it. Switching to the
// weapon restarts its swing, as for a player, so the first hit waits for a full charge too.
_ap_strike(p, target) -> (
    if(tick_time() < global_ap:'attack_at', return(false));
    weapon = _ap_tool(p, 'sword');
    if(weapon == null, weapon = _ap_tool(p, 'axe'));
    if(weapon == null, weapon = _ap_find(p, _(stack) -> stack == null));
    held = weapon != null && weapon < 9 && p ~ 'selected_slot' == weapon;
    _ap_equip(p, weapon);
    if(!held,
        global_ap:'equip_tick' = tick_time();
        global_ap:'attack_at' = tick_time() + 1;
        return(false)
    );
    if(tick_time() < global_ap:'equip_tick' + _ap_attack_delay(p) ||
        !_ap_hit_matches(query(p, 'trace', 3), target), return(false));
    // A strike needs the shield lowered, as for a player; it goes up again while the weapon recharges.
    _ap_shield_down(p);
    _ap_command(p, 'attack once');
    global_ap:'attack_at' = tick_time() + _ap_attack_delay(p);
    global_ap:'kill' = {'entity' -> target, 'pos' -> pos(target), 'tick' -> tick_time()};
    true
);

// Whatever a mob or animal autoplay killed drops is picked up afterwards (bones, arrows, string, leather, feathers,
// a dropped bow...), as a player would. Only items that appeared since the last swing near where the target was
// last seen count, so older junk lying around is left alone.
_ap_collect_kill_drops(p) -> (
    kill = global_ap:'kill';
    if(kill == null, return(false));
    e = kill:'entity';
    if(!query(e, 'removed') && query(e, 'health') > 0,
        // Still alive, for example it fled: forgotten 20 seconds after the last hit.
        if(tick_time() - kill:'tick' > 400, global_ap:'kill' = null);
        return(false)
    );
    since = tick_time() - kill:'tick';
    items = filter(entity_area('item', kill:'pos', [6, 4, 6]), query(_, 'age') <= since + 5);
    if(length(items) == 0 || since > 900, global_ap:'kill' = null; return(false));
    // A chase may have left the surveyed ground; survey from here before walking to the drops.
    here = _ap_cell(p);
    if(!has(global_ap:'graph', here) && global_ap:'anchor' != here && _ap_walkable(here),
        _ap_survey_start(p);
        return(true)
    );
    if(_ap_collect_items(p, items, 'Loot', false), return(true));
    global_ap:'kill' = null;
    false
);

// Runs straight at a target on open ground, as a player chases a mob between swings: only onto walkable ground at
// the same level or a block up or down, never over a drop, into liquid or next to a hazard. Stops `stop` blocks
// short of it. False when the straight way is not walkable (or keeps getting stuck), so the caller can path around.
_ap_chase(p, target, stop) -> (
    if(tick_time() < global_ap:'chase_blocked', return(false));
    here = pos(p);
    delta = pos(target) - here;
    horizontal = sqrt(delta:0 ^ 2 + delta:2 ^ 2);
    if(abs(delta:1) > 2.5, return(false));
    if(horizontal <= stop,
        global_ap:'path' = [];
        global_ap:'goal' = null;
        _ap_halt(p);
        return(true)
    );
    up = [0, 1, 0];
    dir = [delta:0 / horizontal, 0, delta:2 / horizontal];
    cell = _ap_cell(p);
    ahead = map(here + dir * 0.8, floor(_));
    rise = 0;
    if(p ~ 'on_ground' && (ahead:0 != cell:0 || ahead:2 != cell:2),
        rise = first([0, 1, -1], next = [ahead:0, cell:1 + _, ahead:2];
            _ap_walkable(next) && (_ != 1 || _ap_walk_clear(cell + up * 2)));
        if(rise == null, return(false));
        // A diagonal step brushes past the corner of both side cells: neither may hide a drop or liquid.
        if(ahead:0 != cell:0 && ahead:2 != cell:2 &&
            first([[ahead:0, cell:1, cell:2], [cell:0, cell:1, ahead:2]],
                liquid(_) || liquid(_ - up) || (_ap_clear(_) && !solid(_ - up) && !solid(_ - up * 2))) != null,
            return(false))
    );
    // Hardly moving for half a second means something is in the way that the cells do not show.
    from = global_ap:'chase_from';
    if(!global_ap:'moving' || from == null || tick_time() - from:1 > 20,
        global_ap:'chase_from' = [here, tick_time()]
    , tick_time() - from:1 >= 10,
        if(_ap_distance(here, from:0) < 0.04,
            global_ap:'chase_blocked' = tick_time() + 40;
            global_ap:'chase_from' = null;
            return(false)
        );
        global_ap:'chase_from' = [here, tick_time()]
    );
    global_ap:'path' = [];
    global_ap:'goal' = null;
    velocity = p ~ 'motion';
    dy = if(rise == 1 && p ~ 'on_ground', 0.42, velocity:1);
    speed = min(0.26, max(0.08, horizontal - stop));
    global_ap:'last_motion' = [dir:0 * speed, dy, dir:2 * speed];
    if(dy == 0.42, global_ap:'jump_tick' = tick_time());
    modify(p, 'motion', global_ap:'last_motion');
    global_ap:'moving' = true;
    true
);
_ap_trace_block(p, target) -> (
    hit = query(p, 'trace');
    type(hit) == 'block' && pos(hit) == target
);

_ap_hit_matches(hit, target) -> if(type(target) == 'block',
    type(hit) == 'block' && pos(hit) == pos(target), type(target) == 'entity' && hit == target);

_ap_aim_hit(p, target, reach, point) -> (
    if(_ap_hit_matches(query(p, 'trace', reach), target),
        global_ap:'look_target' = null;
        return(true)
    );
    global_ap:'look_exact' = true;
    global_ap:'look_target' = _ap_look_angles(pos(p) + [0, p ~ 'eye_height', 0], point);
    false
);

_ap_box_distance(point, low, high) ->
    reduce(map(range(3), max(low:_ - point:_, 0, point:_ - high:_) ^ 2), _a + _, 0);

_ap_clear(cell) -> loaded(cell) && !liquid(cell) &&
    !_ap_contains(global_ap_hazards, str(block(cell))) &&
    (air(cell) || (block_tags(cell, 'replaceable') && !blocks_movement(cell)));

_ap_walk_clear(cell) -> _ap_clear(cell) || (loaded(cell) && _ap_contains(['torch', 'wall_torch'], str(block(cell))));

_ap_soil(cell) -> loaded(cell) &&
    (block_tags(cell, 'supports_vegetation') || block_tags(cell, 'dirt'));

_ap_walkable(cell) -> (
    if(!_ap_walk_clear(cell) || !_ap_walk_clear(cell + [0, 1, 0]), return(false));
    floor_block = cell + [0, -1, 0];
    if(!loaded(floor_block) || !solid(floor_block) || liquid(floor_block) ||
        block_tags(floor_block, 'leaves'), return(false));
    // Bushes are unsafe to enter, but adjacent cells are needed to pick up their berries.
    all([cell, floor_block],
        center = _;
        all([[0, 0, 0], [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1]],
            loaded(center + _) &&
                (str(block(center + _)) == 'sweet_berry_bush' ||
                    !_ap_contains(global_ap_hazards, str(block(center + _)))))
    )
);

_ap_neighbors(cell) -> (
    result = [];
    for(global_ap_directions,
        side = cell + _;
        for([0, 1, -1],
            next = side + [0, _, 0];
            if(_ap_walkable(next) && (_ != 1 || _ap_walk_clear(cell + [0, 2, 0])),
                put(result, null, next);
                break()
            )
        )
    );
    result
);

_ap_step_allowed(from, to) -> !has(global_ap:'blocked_steps', [from, to]) ||
    global_ap:'blocked_steps':([from, to]) <= tick_time();

_ap_side_step(p) -> (
    here = _ap_cell(p);
    choices = filter(_ap_neighbors(here), _ap_step_allowed(here, _));
    if(length(choices) == 0, return(false));
    bad = global_ap:'blocked_step':1;
    destination = sort_key(choices, [abs(_:1 - here:1), -_ap_distance(_, bad)]):0;
    _ap_begin_terrain(p, [], destination, 'sidestep')
);

_ap_pick_rank(p) -> (
    slot = _ap_tool(p, 'pickaxe');
    if(slot == null, -1, _ap_tool_score(_ap_inventory(p):slot, 'pickaxe'))
);

_ap_dig_level(cell) -> (
    if(hardness(cell) < 0, return(null));
    if(block_tags(cell, 'needs_diamond_tool'), 5,
        block_tags(cell, 'needs_iron_tool'), 4,
        block_tags(cell, 'needs_stone_tool'), 2,
        block_tags(cell, 'mineable/pickaxe'), 1, -1)
);

_ap_safe_floor(cell) -> loaded(cell) && solid(cell) && !liquid(cell) &&
    !block_tags(cell, 'leaves') && !_ap_contains(global_ap_hazards, str(block(cell)));

_ap_falling_block(cell) -> (
    name = str(block(cell));
    _ap_contains(['sand', 'red_sand', 'gravel', 'suspicious_sand', 'suspicious_gravel',
        'anvil', 'chipped_anvil', 'damaged_anvil'], name) || (name ~ '_concrete_powder$') != null
);

_ap_excavatable(cell) -> loaded(cell) &&
    cell:1 > system_info('world_bottom') && cell:1 < system_info('world_top') - 1 &&
    !liquid(cell) && !_ap_contains(global_ap_hazards, str(block(cell))) &&
    !_ap_falling_block(cell) && hardness(cell) >= 0 && block_data(cell) == null;

_ap_dig_area_safe(cell) ->
    all([... global_ap_directions, [0, 1, 0], [0, -1, 0]],
        neighbor = cell + _;
        loaded(neighbor) && (
            name = str(block(neighbor));
            !liquid(neighbor) && !_ap_contains(global_ap_hazards, name) &&
            !_ap_falling_block(neighbor)
        )
    );

_ap_new_navigation(dimension) -> {
    'dimension' -> dimension, 'seen' -> {}, 'supports' -> {}, 'history' -> [], 'workstations' -> {},
    'farmland' -> {}, 'waters' -> [], 'mines' -> []
};

_ap_valid_cell(cell) -> type(cell) == 'list' && length(cell) == 3 &&
    all(cell, type(_) == 'number' && floor(_) == _);

_ap_store_navigation(navigation) -> {
    'dimension' -> navigation:'dimension', 'seen' -> keys(navigation:'seen'),
    'supports' -> map(keys(navigation:'supports'), {'pos' -> _, 'block' -> navigation:'supports':_}),
    'workstations' -> map(keys(navigation:'workstations'), {'pos' -> _, 'block' -> navigation:'workstations':_}),
    'farmland' -> map(keys(navigation:'farmland'),
        {'pos' -> _, 'crop' -> navigation:'farmland':_:0, 'owned' -> navigation:'farmland':_:1}),
    'waters' -> navigation:'waters',
    'mines' -> navigation:'mines',
    'history' -> navigation:'history'
};

_ap_restore_navigation(saved) -> (
    _ap_require(type(saved) == 'map' && type(saved:'dimension') == 'string' &&
        type(saved:'seen') == 'list' && all(saved:'seen', _ap_valid_cell(_)) &&
        type(saved:'supports') == 'list' && all(saved:'supports',
            type(_) == 'map' && _ap_valid_cell(_:'pos') && type(_:'block') == 'string') &&
        type(saved:'history') == 'list' && length(saved:'history') <= 64 &&
        all(saved:'history', type(_) == 'map' && type(_:'kind') == 'string' &&
            _ap_valid_cell(_:'base') && _ap_valid_cell(_:'destination') &&
            type(_:'cells') == 'list' && all(_:'cells', _ap_valid_cell(_)) &&
            type(_:'snapshot') == 'list' && all(_:'snapshot', type(_) == 'map' &&
                _ap_valid_cell(_:'pos') && type(_:'block') == 'string' && type(_:'state') == 'map')),
        'Invalid saved navigation history.');
    navigation = _ap_new_navigation(saved:'dimension');
    for(saved:'seen', put(get(navigation, 'seen'), _, true));
    for(saved:'supports', put(get(navigation, 'supports'), _:'pos', _:'block'));
    if(has(saved, 'workstations'),
        _ap_require(type(saved:'workstations') == 'list' && all(saved:'workstations', type(_) == 'map' &&
            _ap_valid_cell(_:'pos') && _ap_contains(global_ap_workstations, _:'block')), 'Invalid saved workstations.');
        for(saved:'workstations', put(get(navigation, 'workstations'), _:'pos', _:'block'))
    );
    if(has(saved, 'farmland'),
        _ap_require(type(saved:'farmland') == 'list' && all(saved:'farmland', type(_) == 'map' &&
            _ap_valid_cell(_:'pos') && type(_:'crop') == 'string' && (_:'crop' == '' || has(global_ap_crops, _:'crop'))),
            'Invalid saved farmland.');
        for(saved:'farmland', put(get(navigation, 'farmland'), _:'pos', [_:'crop', bool(_:'owned')]))
    );
    if(has(saved, 'waters'),
        _ap_require(type(saved:'waters') == 'list' && length(saved:'waters') <= 16 && all(saved:'waters',
            type(_) == 'map' && _ap_valid_cell(_:'pos') && _ap_contains(['river', 'open'], _:'kind')),
            'Invalid saved water bodies.');
        navigation:'waters' = saved:'waters'
    );
    if(has(saved, 'mines'),
        _ap_require(type(saved:'mines') == 'list' && length(saved:'mines') <= 16 && all(saved:'mines',
            type(_) == 'map' && _ap_valid_cell(_:'pos') && _ap_valid_cell(_:'bottom') &&
            _ap_valid_cell(_:'direction') && type(_:'steps') == 'number'),
            'Invalid saved mine entrances.');
        navigation:'mines' = saved:'mines'
    );
    navigation:'history' = saved:'history';
    navigation
);

_ap_navigation_dimension(p) -> (
    if(global_ap:'navigation':'dimension' != p ~ 'dimension',
        global_ap:'excavated' = {};
        global_ap:'station_choices' = [];
        global_ap:'navigation' = _ap_new_navigation(p ~ 'dimension'))
);

_ap_route_support_protected(supports, cell) -> (
    if(!has(supports, cell), return(false));
    if(!loaded(cell) || str(block(cell)) == supports:cell, return(true));
    delete(supports, cell);
    false
);

_ap_record_placement(p) -> (
    op = global_ap:'operation';
    if(p == null || p ~ 'removed' || op == null || !_ap_contains(['build', 'pillar'], op:'kind') ||
        op:'dimension' != p ~ 'dimension', return());
    cell = op:'result';
    job = global_ap:'terrain';
    tree = global_ap:'tree';
    // Blocks placed to reach high logs are taken down again, so they are scaffold rather than protected supports.
    if(job != null && job:'purpose' == 'tree' && tree != null,
        if(tree:'scaffold' == null, tree:'scaffold' = []);
        if(loaded(cell) && str(block(cell)) == op:'expected' && first(tree:'scaffold', _:'pos' == cell) == null,
            put(get(tree, 'scaffold'), null, {'pos' -> cell, 'item' -> op:'expected'});
            _ap_save(p)
        );
        return()
    );
    supports = global_ap:'navigation':'supports';
    if(loaded(cell) && str(block(cell)) == op:'expected' && supports:cell != op:'expected',
        put(supports, cell, op:'expected');
        _ap_save(p)
    )
);

_ap_terrain_fingerprint(job) -> (
    cells = {};
    for([job:'base', job:'destination', ... job:'cells'],
        center = _;
        for([[0, 0, 0], ... global_ap_directions, [0, -1, 0], [0, 1, 0]],
            put(cells, center + _, true))
    );
    positions = sort(keys(cells));
    if(!all(positions, loaded(_)), return(null));
    {'kind' -> job:'kind', 'base' -> job:'base', 'destination' -> job:'destination',
        'cells' -> job:'cells',
        'snapshot' -> map(positions, {'pos' -> _, 'block' -> str(block(_)), 'state' -> block_state(_)})}
);

_ap_terrain_allowed(history, purpose, fingerprint) ->
    fingerprint != null && (purpose != 'explore' || !_ap_contains(history, fingerprint));

_ap_remember_terrain(history, fingerprint) -> (
    if(fingerprint == null || _ap_contains(history, fingerprint), return());
    put(history, null, copy(fingerprint));
    if(length(history) > 64, delete(history, 0))
);

_ap_prepare_terrain(p, job) -> (
    if(job:'purpose' != 'explore', return(true));
    fingerprint = _ap_terrain_fingerprint(job);
    if(!_ap_terrain_allowed(global_ap:'navigation':'history', job:'purpose', fingerprint),
        _ap_trace(p, 'terrain_cycle_rejected', {'kind' -> job:'kind', 'base' -> job:'base',
            'destination' -> job:'destination', 'unloaded' -> fingerprint == null});
        return(false)
    );
    job:'fingerprint' = fingerprint;
    true
);

_ap_complete_terrain(job) ->
    _ap_remember_terrain(global_ap:'navigation':'history', job:'fingerprint');

_ap_protected_support(cell) ->
    has(global_ap:'navigation':'workstations', cell) || has(global_ap:'navigation':'workstations', cell + [0, 1, 0]) ||
    has(global_ap:'navigation':'farmland', cell) || has(global_ap:'navigation':'farmland', cell + [0, -1, 0]) ||
    first(['table', 'furnace'], global_ap:_ != null &&
        (cell == global_ap:_ || cell == global_ap:_ + [0, -1, 0])) != null ||
    first(global_ap:'mining_route', cell == _ + [0, -1, 0]) != null ||
    _ap_route_support_protected(global_ap:'navigation':'supports', cell);

_ap_safe_dig(p, cell, below) -> (
    if(!_ap_excavatable(cell) || _ap_protected_support(cell) || !_ap_dig_area_safe(cell) || _ap_ore_kept(p, cell),
        return(false));
    job = global_ap:'terrain';
    if(job != null && job:'kind' == 'descend' && _ap_contains(job:'cells', cell),
        return(_ap_descent_safe(p, job)));
    if(cell:1 < (_ap_cell(p)):1 && !_ap_safe_floor(cell + [0, -1, 0]), return(false));
    if(cell == _ap_cell(p) + [0, -1, 0] && (!below || !_ap_safe_floor(cell + [0, -1, 0])), return(false));
    true
);

_ap_fall_allowed(height, safe_distance, multiplier, health, allow_damage) -> (
    damage = ceil(max(0, height - safe_distance) * multiplier);
    height > 0 && height <= 4 && (damage == 0 || (allow_damage && damage <= 1 && health - damage >= 12))
);

_ap_descent_column(base, destination) -> (
    depth = base:1 - destination:1;
    if(depth < 1 || depth > 4 || _ap_horizontal_distance(base, destination) > 1 ||
        !_ap_safe_floor(destination + [0, -1, 0]) ||
        !_ap_dig_area_safe(destination + [0, -1, 0]), return(null));
    cells = map(range(base:1 + 1, destination:1 - 1, -1), [destination:0, _, destination:2]);
    if(!all(cells, (_ap_clear(_) || _ap_excavatable(_)) && _ap_dig_area_safe(_)), return(null));
    // Descend through a gap or canopy, not an endless shaft through otherwise level ground.
    if(first(cells, _:1 < base:1 && (_ap_clear(_) || block_tags(_, 'leaves'))) == null, return(null));
    cells
);

_ap_descent_plan(p, base, destination, allow_damage) -> (
    if(!_ap_fall_allowed(base:1 - destination:1, query(p, 'attribute', 'safe_fall_distance'),
        query(p, 'attribute', 'fall_damage_multiplier'), p ~ 'health', allow_damage), return(null));
    cells = _ap_descent_column(base, destination);
    if(cells == null || first(cells, !_ap_clear(_) && (_ap_protected_support(_) || _ap_ore_kept(p, _))) != null,
        return(null));
    {'kind' -> 'descend', 'base' -> base, 'destination' -> destination,
        'cells' -> cells, 'allow_damage' -> allow_damage, 'phase' -> 'descend', 'since' -> tick_time()}
);

_ap_descent_safe(p, job) -> (
    cells = _ap_descent_column(job:'base', job:'destination');
    remaining = max(0, (p ~ 'y') - job:'destination':1);
    cells != null && first(cells, !_ap_clear(_) && (_ap_protected_support(_) || _ap_ore_kept(p, _))) == null &&
        (remaining == 0 || _ap_fall_allowed(remaining, query(p, 'attribute', 'safe_fall_distance'),
            query(p, 'attribute', 'fall_damage_multiplier'), p ~ 'health', job:'allow_damage'))
);

_ap_descent_target(base, destination, preferred, purpose, seen, here) -> (
    _ap_require(_ap_contains(['explore', 'return', 'escape'], purpose), 'Unknown descent purpose.');
    // Landing where walking already gets would only climb up to drop back down, over and over.
    if(destination == here || has(global_ap:'graph', destination), return(false));
    if(purpose == 'explore', !has(seen, destination) && !(_ap_caving() && _ap_zone_explored(destination)),
        purpose == 'return', preferred != null && _ap_distance(destination, preferred) < _ap_distance(base, preferred) &&
            _ap_distance(destination, preferred) < _ap_distance(here, preferred),
        true)
);

_ap_descend(p, preferred, allow_damage, purpose) -> (
    if(!p ~ 'on_ground', return(false));
    here = _ap_cell(p);
    nodes = filter(keys(global_ap:'graph'), _ap_walkable(_));
    if(!_ap_contains(nodes, here) && _ap_clear(here) && _ap_clear(here + [0, 1, 0]), put(nodes, null, here));
    plans = [];
    for(nodes,
        base = _;
        for([[0, 0, 0], ... global_ap_directions],
            side = base + _;
            for([1, 2, 3, 4],
                destination = side - [0, _, 0];
                if(!_ap_descent_target(base, destination, preferred, purpose, global_ap:'navigation':'seen', here) ||
                    !_ap_build_allowed(destination) ||
                    !_ap_step_allowed(base, destination) ||
                    _ap_horizontal_distance(destination, global_ap:'home') > _ap_search_limit() ^ 2,
                    continue());
                if(!_ap_safe_floor(destination + [0, -1, 0]), continue());
                plan = _ap_descent_plan(p, base, destination, allow_damage);
                if(plan != null, put(plans, null, plan))
            )
        )
    );
    for(sort_key(plans, [
        ceil(max(0, _:'base':1 - _:'destination':1 - query(p, 'attribute', 'safe_fall_distance')) *
            query(p, 'attribute', 'fall_damage_multiplier')),
        length(filter(_:'cells', !_ap_clear(_))), _ap_distance(_:'base', here),
        _:'base':1 - _:'destination':1
    ]),
        plan = _;
        if(plan:'base' != here && _ap_path(here, plan:'base', global_ap:'graph') == null, continue());
        plan:'purpose' = purpose;
        if(!_ap_prepare_terrain(p, plan), continue());
        _ap_abort(p);
        _ap_close_crafting();
        _ap_close_furnace();
        global_ap:'recovering' = false;
        if(_ap_walkable(plan:'base'), plan:'approach' = plan:'base');
        global_ap:'terrain' = plan;
        _ap_trace(p, 'descent_started', plan);
        return(true)
    );
    false
);

_ap_descent_tick(p, job) -> (
    destination = job:'destination';
    _ap_intent('Navigate: descending to checked ground', false);
    here = pos(p);
    delta = _ap_center(destination) - here;
    horizontal = sqrt(delta:0 ^ 2 + delta:2 ^ 2);
    _ap_require(horizontal <= 1.8 && here:1 <= job:'base':1 + 0.3 && here:1 >= destination:1 - 0.3,
        'Displaced from the checked descent corridor.');
    if(_ap_at_waypoint(here, destination, 0.06) && p ~ 'on_ground',
        _ap_require(_ap_walkable(destination), 'The descent landing became unsafe.');
        _ap_halt(p);
        _ap_trace(p, 'descent_finished', {'destination' -> destination});
        _ap_complete_terrain(job);
        global_ap:'terrain' = null;
        global_ap:'blocked_step' = null;
        if(job:'restep' != null && job:'restep' > 0 && _ap_restep(p, job:'restep', job:'base'), return(true));
        _ap_survey_start(p);
        _ap_save(p);
        return(true)
    );
    _ap_require(_ap_descent_safe(p, job),
        'The descent corridor or landing became unsafe.');
    target = first(job:'cells', !_ap_clear(_));
    if(p ~ 'on_ground' && target != null &&
        (target:1 >= floor(here:1) || horizontal < 0.06),
        _ap_halt(p);
        _ap_require(_ap_break(p, target, 'terrain'), 'No reachable viewpoint for clearing the descent.');
        return(true)
    );
    if(!global_ap:'moving' || _ap_distance(here, global_ap:'stuck_pos') > 0.09,
        global_ap:'stuck_pos' = here;
        global_ap:'stuck_since' = time()
    );
    _ap_require(time() - global_ap:'stuck_since' < 5000, 'The checked descent made no movement progress.');
    speed = _ap_walk_speed(horizontal, 0.12, p ~ 'ping');
    direction = if(horizontal > 0.001, [delta:0 / horizontal, 0, delta:2 / horizontal], [0, 0, 0]);
    global_ap:'last_motion' = [direction:0 * speed, (p ~ 'motion'):1, direction:2 * speed];
    modify(p, 'motion', global_ap:'last_motion');
    global_ap:'moving' = true;
    angles = _ap_navigation_angles(here, destination, []);
    if(angles != null, _ap_set_angles(p, angles));
    true
);

_ap_begin_terrain(p, cells, destination, kind) -> (
    here = _ap_cell(p);
    if(!all(cells, if(kind == 'carve', _ap_carve_safe(p, _, here), _ap_clear(_) || _ap_safe_dig(p, _, kind == 'drop'))),
        return(false));
    if(destination != null && !_ap_safe_floor(destination + [0, -1, 0]), return(false));
    resource = global_ap:'mining_resource';
    mining_target = global_ap:'mining_target';
    _ap_abort(p);
    global_ap:'mining_resource' = resource;
    global_ap:'mining_target' = mining_target;
    _ap_close_crafting();
    _ap_close_furnace();
    global_ap:'recovering' = false;
    global_ap:'terrain' = {
        'cells' -> cells, 'destination' -> destination, 'kind' -> kind,
        'base' -> _ap_cell(p), 'phase' -> 'clear', 'since' -> tick_time()
    };
    _ap_trace(p, 'terrain_started', {'kind' -> kind, 'destination' -> destination});
    _ap_intent('Navigate: ' + if(kind == 'down', 'digging a staircase', kind == 'drop', 'checking a step below',
        kind == 'carve', 'cutting a way through', 'clearing safe headroom'), false);
    true
);

_ap_clear_passage(p, cell) -> (
    cells = [cell + [0, 1, 0], cell];
    if(all(cells, _ap_clear(_)), return(false));
    _ap_begin_terrain(p, cells, cell, 'clear')
);

_ap_building_stack(stack) -> stack != null &&
    (_ap_contains(global_ap_building, stack:0) || item_tags(stack:0, 'planks'));

_ap_building_slot(p) -> (
    stacks = _ap_inventory(p);
    slots = filter(range(36), _ap_building_stack(stacks:_));
    if(length(slots) == 0, null,
        sort_key(slots, [if(_ap_contains(global_ap_building, stacks:_:0), 0, 1), -stacks:_:1]):0)
);

_ap_building_drop(p, cell) -> (
    if(!_ap_safe_dig(p, cell, false), return(false));
    level = _ap_dig_level(cell);
    if(level > 0 && _ap_pick_rank(p) < level, return(false));
    _ap_contains(global_ap_building, str(block(cell)))
);

_ap_gather_building(p) -> (
    if(_ap_collect_items(p, filter(entity_area('item', p, [4, 3, 4]), _ap_building_stack(query(_, 'item'))),
        'Build route', false), return(true));
    here = _ap_cell(p);
    cells = [... map([1, 2, 3, 4, 5], here + [0, _, 0]),
        ... map(global_ap_directions, here + _ + [0, 1, 0]),
        ... map(global_ap_directions, here + _),
        ... map(global_ap_directions, here + _ + [0, -1, 0])];
    for(cells,
        if(_ap_building_drop(p, _), return(_ap_begin_terrain(p, [_], null, 'clear')))
    );
    false
);

_ap_build_clearance(base, destination) -> if(destination:1 > base:1,
    [base + [0, 2, 0], destination + [0, 1, 0], destination],
    [destination + [0, 1, 0], destination]);

_ap_build_area_safe(destination) -> (
    if(destination:1 <= system_info('world_bottom') || destination:1 >= system_info('world_top') - 2,
        return(false));
    all([-1, 0, 1, 2, 3],
        cell = destination + [0, _, 0];
        all([[0, 0, 0], ... global_ap_directions, [0, -1, 0], [0, 1, 0]],
            neighbor = cell + _;
            loaded(neighbor) && !liquid(neighbor) &&
                !_ap_contains(global_ap_hazards, str(block(neighbor))) && !_ap_falling_block(neighbor)
        )
    )
);

_ap_build_allowed(key) -> !has(global_ap:'building_blocked', key) ||
    global_ap:'building_blocked':key <= tick_time();

_ap_can_build_step(p, base, destination) -> (
    floor = destination + [0, -1, 0];
    _ap_walkable(base) && _ap_clear(floor) && !_ap_contains(global_ap:'mining_route', floor) &&
        _ap_build_allowed(destination) && _ap_build_area_safe(destination) &&
        all(_ap_build_clearance(base, destination), _ap_clear(_) || _ap_safe_dig(p, _, false))
);

_ap_build_support(cell) -> _ap_safe_floor(cell) && block_data(cell) == null && str(block(cell)) != 'crafting_table' &&
    (_ap_dig_level(cell) != null || block_tags(cell, 'planks') || block_tags(cell, 'logs'));

_ap_build_placement(p, destination) -> (
    floor = destination + [0, -1, 0];
    nodes = keys(global_ap:'graph');
    here = _ap_cell(p);
    if(!_ap_contains(nodes, here) && _ap_walkable(here), put(nodes, null, here));
    for(global_ap_build_faces,
        face = _:0;
        offset = _:1;
        support = floor - offset;
        if(!_ap_build_support(support), continue());
        point = support + [0.5, 0.5, 0.5] + offset * 0.49;
        plane = support + [0.5, 0.5, 0.5] + offset * 0.5;
        stances = filter(nodes,
            eye = _ap_center(_) + [0, p ~ 'eye_height', 0];
            _ != floor && _ + [0, 1, 0] != floor && _ap_walkable(_) &&
                _ap_distance(eye, point) <= 17.64 &&
                reduce((eye - plane) * offset, _a + _, 0) > 0.02 &&
                _ap_build_allowed([floor, support, face, _]));
        stances = sort_key(stances, _ap_distance(_ap_center(_), pos(p)));
        for(slice(stances, 0, min(8, length(stances))),
            if(_ap_path(here, _, global_ap:'graph') != null,
                return({'support' -> support, 'face' -> face, 'offset' -> offset,
                    'point' -> point, 'stance' -> _, 'result' -> floor})
            )
        )
    );
    null
);

_ap_start_build(p, base, destination, purpose) -> (
    if(!_ap_can_build_step(p, base, destination) || _ap_building_slot(p) == null ||
        _ap_path(_ap_cell(p), base, global_ap:'graph') == null ||
        _ap_build_placement(p, destination) == null, return(false));
    job = {
        'kind' -> 'build', 'base' -> base, 'approach' -> base, 'destination' -> destination,
        'cells' -> _ap_build_clearance(base, destination), 'phase' -> 'clear', 'purpose' -> purpose,
        'placement' -> null, 'attempts' -> 0, 'item' -> null, 'since' -> tick_time()
    };
    if(!_ap_prepare_terrain(p, job), return(false));
    resource = global_ap:'mining_resource';
    mining_target = global_ap:'mining_target';
    _ap_abort(p);
    global_ap:'mining_resource' = resource;
    global_ap:'mining_target' = mining_target;
    _ap_close_crafting();
    _ap_close_furnace();
    global_ap:'recovering' = false;
    global_ap:'terrain' = job;
    _ap_trace(p, 'route_build_started', {'base' -> base, 'destination' -> destination});
    true
);

_ap_terrain_travel(p, cell) -> (
    if(_ap_at_waypoint(pos(p), cell, 0.06) && p ~ 'on_ground', _ap_halt(p); return(true));
    // Straight above the cell, e.g. after breaking the block underfoot: falling gets there, not walking.
    here = pos(p);
    if(abs(here:0 - cell:0 - 0.5) < 0.31 && abs(here:2 - cell:2 - 0.5) < 0.31 && here:1 > cell:1 &&
        here:1 < cell:1 + 3 && _ap_walk_clear(cell) && _ap_walk_clear(cell + [0, 1, 0]), return(false));
    _ap_require(_ap_walkable(cell) && _ap_navigate(p, cell), 'The construction approach is no longer reachable.');
    if(length(global_ap:'path') > 0, _ap_follow_path(p));
    false
);

_ap_build_tick(p, job) -> (
    destination = job:'destination';
    floor = destination + [0, -1, 0];
    _ap_intent('Build route: placing a safe foothold', false);
    _ap_require(_ap_build_area_safe(destination), 'The construction area became unsafe.');
    if(job:'item' != null && str(block(floor)) == job:'item',
        _ap_require(_ap_walkable(destination), 'The placed foothold has no safe headroom.');
        put(get(global_ap, 'graph'), destination, true);
        if(job:'phase' != 'walk',
            job:'phase' = 'walk';
            steps = global_ap:'blocked_steps';
            for(keys(steps), if(_:1 == destination, delete(steps, _)));
            _ap_trace(p, 'building_floor_verified', {'destination' -> destination})
        );
        if(!_ap_terrain_travel(p, destination), return(true));
        _ap_trace(p, 'route_build_finished', {'destination' -> destination, 'item' -> job:'item'});
        _ap_complete_terrain(job);
        global_ap:'terrain' = null;
        global_ap:'blocked_step' = null;
        _ap_survey_start(p);
        _ap_save(p);
        return(true)
    );
    _ap_require(_ap_clear(floor), 'The planned foothold is occupied.');
    plan = job:'placement';
    if(plan == null,
        plan = _ap_build_placement(p, destination);
        _ap_require(plan != null, 'No visible, reachable attachment face for the foothold.');
        job:'placement' = plan;
        _ap_trace(p, 'building_face_selected', plan)
    );
    if(!_ap_terrain_travel(p, plan:'stance'), return(true));
    _ap_require(_ap_build_support(plan:'support'), 'The construction support changed.');
    if(!_ap_aim(p, plan:'point'), return(true));
    hit = query(p, 'trace', 4.5, 'blocks', 'exact');
    plane = plan:'support' + [0.5, 0.5, 0.5] + plan:'offset' * 0.5;
    if(!_ap_trace_block(p, plan:'support') || hit == null ||
        abs(reduce((hit - plane) * plan:'offset', _a + _, 0)) > 0.01,
        put(get(global_ap, 'building_blocked'), [floor, plan:'support', plan:'face', plan:'stance'], tick_time() + 400);
        job:'attempts' += 1;
        _ap_trace(p, 'building_face_rejected', plan);
        job:'placement' = null;
        _ap_require(job:'attempts' < 8, 'Could not find a reliable placement face.');
        return(true)
    );
    slot = _ap_building_slot(p);
    _ap_require(slot != null, 'No building blocks remain for the foothold.');
    job:'item' = _ap_inventory(p):slot:0;
    _ap_equip(p, slot);
    global_ap:'operation' = {'kind' -> 'build', 'target' -> plan:'support', 'face' -> plan:'face',
        'result' -> floor, 'expected' -> job:'item', 'since' -> time(), 'dimension' -> p ~ 'dimension'};
    _ap_command(p, 'use once');
    true
);

_ap_dig_up(p) -> (
    here = _ap_cell(p);
    for(global_ap_directions,
        cell = here + _ + [0, 1, 0];
        if(_ap_safe_floor(cell + [0, -1, 0]) &&
            _ap_begin_terrain(p, [here + [0, 2, 0], cell + [0, 1, 0], cell], cell, 'up'), return(true))
    );
    false
);

// Stranded with nowhere to walk and open air dropping away beside it, as on top of a pillar or a lone ledge:
// get down like a player, by a damage-free drop to any landing, by breaking the block underfoot one at a time
// (its own pillar included, which is no longer needed as a support), or as a last resort by a slightly damaging drop.
// With a target that is not clearly lower, footholds toward it are tried first and getting down is the fallback.
_ap_get_down(p, preferred, force) -> (
    here = _ap_cell(p);
    up = [0, 1, 0];
    if(!force && preferred != null && preferred:1 > here:1 - 4, return(false));
    if(!p ~ 'on_ground' || first(keys(global_ap:'graph'), _ != here) != null ||
        first(global_ap_directions, _ap_clear(here + _) && _ap_clear(here + _ - up)) == null, return(false));
    if(_ap_descend(p, preferred, false, 'escape'), return(true));
    below = here - up;
    if(_ap_safe_floor(below - up) && _ap_excavatable(below) && _ap_dig_area_safe(below) &&
        !_ap_ore_kept(p, below) && first(global_ap:'mining_route', _ == here) == null,
        delete(global_ap:'navigation':'supports', below);
        if(_ap_begin_terrain(p, [below], below, 'drop'),
            _ap_trace(p, 'pillar_down', {'from' -> here, 'block' -> str(block(below))});
            return(true)
        )
    );
    _ap_descend(p, preferred, true, 'escape')
);

_ap_expand_route(p, preferred) -> (
    here = _ap_cell(p);
    if(!_ap_walkable(here), return(false));
    if(_ap_get_down(p, preferred, false), return(true));
    purpose = if(global_ap:'defending', 'escape', preferred != null, 'return', 'explore');
    if(_ap_descend(p, preferred, false, purpose), return(true));
    candidates = [];
    for(keys(global_ap:'graph'),
        base = _;
        for(global_ap_directions,
            side = base + _;
            for([0, 1],
                destination = side + [0, _, 0];
                if(_ap_horizontal_distance(destination, global_ap:'home') > _ap_search_limit() ^ 2,
                    continue());
                if(!_ap_clear(destination + [0, -1, 0]), continue());
                // Avoid expensive stance/clearance searches for steps with no higher landing nearby.
                if(destination:1 > base:1 && destination != preferred &&
                    first(global_ap_directions, _ap_safe_floor(destination + _ + [0, -1, 0]) ||
                        _ap_safe_floor(destination + _)) == null, continue());
                // Raising a step just to descend onto the same open plain would waste blocks.
                useful = destination == preferred || first(_ap_neighbors(destination),
                    _ != base && !has(global_ap:'graph', _) &&
                        (destination:1 == base:1 || _:1 >= destination:1)) != null;
                if(useful && _ap_can_build_step(p, base, destination),
                    put(candidates, null, [base, destination]))
            )
        )
    );
    if(_ap_building_slot(p) != null,
        for(sort_key(candidates, if(preferred == null, _ap_distance(_:0, here), _ap_distance(_:1, preferred))),
            if(_ap_start_build(p, _:0, _:1, purpose), return(true))
        )
    , length(candidates) > 0 && _ap_gather_building(p),
        return(true)
    );
    // Do not turn an exhausted search on an open plain into an endless tower.
    roof = first(map([2, 3, 4, 5], here + [0, _, 0]), !_ap_clear(_));
    confined = (roof != null && _ap_safe_dig(p, roof, false)) ||
        first(global_ap_directions,
            side = here + _;
            first([1, 2, 3], !_ap_clear(side + [0, _, 0])) != null) != null;
    if(confined,
        if(_ap_pillar(p, purpose), return(true));
        if(_ap_building_slot(p) == null && _ap_gather_building(p), return(true));
        if(_ap_dig_up(p), return(true))
    );
    if(_ap_descend(p, preferred, true, purpose), return(true));
    if(_ap_get_down(p, preferred, true), return(true));
    _ap_trace(p, 'route_expansion_unavailable', {'confined' -> confined,
        'has_building_blocks' -> _ap_building_slot(p) != null});
    false
);

_ap_pillar(p, purpose) -> (
    here = _ap_cell(p);
    cells = map([1, 2, 3], here + [0, _, 0]);
    if(here:1 >= system_info('world_top') - 3 || _ap_contains(global_ap:'mining_route', here) ||
        !_ap_walk_clear(here) || !_ap_build_area_safe(here) ||
        !all(cells, _ap_clear(_) || _ap_safe_dig(p, _, false)) ||
        !_ap_safe_floor(here + [0, -1, 0]) || _ap_interactive(here + [0, -1, 0]), return(false));
    slot = _ap_building_slot(p);
    if(slot == null && first(cells, !_ap_clear(_) && _ap_building_drop(p, _)) == null, return(false));
    job = {'kind' -> 'pillar', 'base' -> here, 'destination' -> here + [0, 1, 0],
        'phase' -> 'clear', 'purpose' -> purpose, 'cells' -> cells, 'item' -> null, 'since' -> tick_time()};
    if(!_ap_prepare_terrain(p, job), return(false));
    _ap_abort(p);
    _ap_close_crafting();
    _ap_close_furnace();
    global_ap:'recovering' = false;
    global_ap:'terrain' = job;
    _ap_trace(p, 'pillar_started', {'base' -> here, 'clearance' -> cells});
    true
);

// Raises the player one block in place after it dropped into a gap of a staircase it is cutting, until the step from
// `from` is a single block again. Without building blocks or room the drop stays as it is.
_ap_restep(p, count, from) -> (
    if(!_ap_pillar(p, 'return'), return(false));
    job = global_ap:'terrain';
    job:'restep' = count - 1;
    job:'from' = from;
    _ap_trace(p, 'stair_gap_filling', {'at' -> _ap_cell(p), 'from' -> from, 'blocks' -> count});
    true
);

_ap_try_escape(p) -> (
    here = _ap_cell(p);
    head = first(map([1, 2, 3], here + [0, _, 0]), !_ap_clear(_));
    if(head != null && _ap_safe_dig(p, head, false),
        return(_ap_begin_terrain(p, [head], null, 'clear')));
    for(global_ap_directions,
        cell = here + _;
        if(first([cell, cell + [0, 1, 0]], block_tags(_, 'leaves')) != null &&
            _ap_clear_passage(p, cell), return(true))
    );
    if(length(_ap_neighbors(here)) > 0, return(false));
    if(_ap_walkable(here), return(_ap_expand_route(p, null)));
    if(_ap_descend(p, null, false, 'escape'), return(true));
    if(_ap_dig_up(p), return(true));
    if(_ap_pillar(p, 'escape'), return(true));
    _ap_descend(p, null, true, 'escape')
);

_ap_terrain_tick(p) -> (
    job = global_ap:'terrain';
    if(job == null, return(false));
    // Terrain jobs settle at a fixed destination rather than continuously retargeting a retreat.
    global_ap:'defending' = false;
    if(job:'purpose' == 'tree', _ap_wood_intent('pillaring up to reach high logs'),
        _ap_intent('Navigate: ' + if(job:'kind' == 'pillar' && job:'from' != null, 'filling a gap in the staircase',
            job:'kind' == 'pillar', 'building a pillar out',
            job:'kind' == 'down', 'digging a staircase', 'clearing terrain'), false));
    if(job:'approach' != null,
        if(!_ap_terrain_travel(p, job:'approach'), return(true));
        delete(job, 'approach')
    );
    if(length(global_ap:'path') > 0, _ap_follow_path(p); return(true));
    if(job:'kind' == 'descend', return(_ap_descent_tick(p, job)));
    if(job:'kind' == 'pillar',
        base = job:'base';
        _ap_require(_ap_build_area_safe(base), 'The pillar area became unsafe.');
        if(job:'phase' == 'clear',
            // Grass, leaf litter, snow or a torch in the stance would catch the click meant for the floor below.
            if(!air(base) && _ap_walk_clear(base),
                if(!_ap_break(p, base, 'terrain') && length(global_ap:'path') == 0,
                    _ap_require(_ap_mining_stance(p, base, base) != null,
                        'No reachable viewpoint for clearing the pillar base.')
                );
                return(true)
            );
            cell = first(job:'cells', !_ap_clear(_));
            if(cell != null,
                _ap_require(_ap_safe_dig(p, cell, false), 'Pillar headroom became unsafe to mine.');
                if(!_ap_break(p, cell, 'terrain') && length(global_ap:'path') == 0,
                    _ap_require(_ap_mining_stance(p, cell, cell) != null,
                        'No reachable viewpoint for clearing pillar headroom.')
                );
                return(true)
            );
            slot = _ap_building_slot(p);
            if(slot == null,
                if(job:'clear_since' == null, job:'clear_since' = tick_time());
                _ap_require(tick_time() - job:'clear_since' < 60, 'No building blocks collected for the pillar.');
                return(true)
            );
            job:'item' = _ap_inventory(p):slot:0;
            job:'phase' = 'aim';
            job:'since' = tick_time()
        );
        if(str(block(base)) == job:'item',
            if(p ~ 'on_ground' && (p ~ 'y') >= base:1 + 0.9,
                _ap_trace(p, 'pillar_finished', {'base' -> base, 'item' -> job:'item'});
                _ap_complete_terrain(job);
                global_ap:'terrain' = null;
                global_ap:'blocked_step' = null;
                if(job:'restep' != null && job:'restep' > 0 && _ap_restep(p, job:'restep', job:'from'), return(true));
                _ap_survey_start(p);
                _ap_save(p)
            );
            return(true)
        );
        _ap_require(tick_time() - job:'since' < 100, 'Pillar placement made no progress.');
        if(job:'phase' == 'aim',
            if(!_ap_terrain_travel(p, base), return(true));
            _ap_halt(p);
            if(!_ap_aim(p, _ap_center(base) + [0, -0.01, 0]), return(true));
            _ap_equip(p, _ap_find(p, _(stack, outer(job)) -> stack != null && stack:0 == job:'item'));
            global_ap:'jump_tick' = tick_time();
            global_ap:'last_motion' = [0, 0.42, 0];
            _ap_trace(p, 'jump_requested', {'kind' -> 'pillar', 'base' -> base});
            modify(p, 'motion', global_ap:'last_motion');
            job:'phase' = 'jump';
            job:'jump_tick' = tick_time();
            return(true)
        );
        if((p ~ 'y') >= base:1 + 1.02,
            _ap_use_block(p, base + [0, -1, 0], base, job:'item', 'pillar', null)
        , p ~ 'on_ground' && tick_time() > job:'jump_tick' + 2,
            job:'phase' = 'aim'
        );
        return(true)
    );
    cell = first(job:'cells', !_ap_clear(_));
    if(cell != null,
        carving = job:'kind' == 'carve';
        // The pickaxe just broke: stop digging stone by hand while a new one can be made from what is carried; the
        // planner makes it first. Given up for 30 seconds if that does not happen, so digging is never stuck.
        if(_ap_mining_focus() && p ~ 'on_ground' && _ap_pick_rank(p) < 1 &&
            (level = _ap_dig_level(cell); level != null && level >= 1) &&
            tick_time() > global_ap:'pickaxe_pause' + 600 && _ap_replacement_pickaxe(p) != null,
            global_ap:'pickaxe_pause' = tick_time();
            _ap_trace(p, 'terrain_paused_for_pickaxe', {'kind' -> job:'kind', 'cell' -> cell});
            global_ap:'terrain' = null;
            return(false)
        );
        _ap_require(if(carving, _ap_carve_safe(p, cell, job:'base'), _ap_safe_dig(p, cell, job:'kind' == 'drop')),
            'Excavation would expose unsafe terrain.');
        _ap_require(_ap_box_distance(pos(p) + [0, p ~ 'eye_height', 0], cell, cell + [1, 1, 1]) <= 20.25,
            'Excavation target moved out of reach.');
        if(!_ap_break(p, cell, if(carving, 'carve', 'terrain')) && length(global_ap:'path') == 0,
            _ap_require(_ap_mining_stance(p, cell,
                if(job:'kind' == 'drop', null, cell)) != null, 'No reachable viewpoint for clearing terrain.')
        );
        return(true)
    );
    if(job:'kind' == 'build', return(_ap_build_tick(p, job)));
    destination = job:'destination';
    if(destination != null,
        _ap_require(_ap_walkable(destination), 'The excavated destination is not safe to enter.');
        put(get(global_ap, 'graph'), destination, true);
        if(!_ap_terrain_travel(p, destination), return(true))
    );
    if(_ap_contains(['down', 'drop'], job:'kind'),
        route = global_ap:'mining_route';
        put(route, null, job:'base');
        put(get(global_ap, 'excavated'), destination, true)
    );
    global_ap:'terrain' = null;
    global_ap:'blocked_step' = null;
    _ap_survey_start(p);
    _ap_save(p);
    true
);

_ap_dig_down(p) -> (
    // There is no depth cap; every step still needs a checked landing above the world minimum.
    here = _ap_cell(p);
    directions = [global_ap:'mining_direction', ... filter(global_ap_directions, _ != global_ap:'mining_direction')];
    for(directions,
        cell = here + _ + [0, -1, 0];
        if(!has(global_ap:'excavated', cell) &&
            _ap_begin_terrain(p, [cell + [0, 2, 0], cell + [0, 1, 0], cell], cell, 'down'),
            global_ap:'mining_direction' = _;
            return(true)
        )
    );
    cell = here + [0, -1, 0];
    supplies = reduce(_ap_inventory(p), _a + if(_ap_building_stack(_), _:1, 0), 0);
    if(supplies > length(global_ap:'mining_route') &&
        _ap_begin_terrain(p, [cell], cell, 'drop'), return(true));
    _ap_blocked('Blocked: no safe excavation route; refusing fluids, falling blocks or an unchecked drop.');
    false
);

_ap_return_surface(p) -> (
    route = global_ap:'mining_route';
    if(length(route) == 0, return(false));
    goal = route:(length(route) - 1);
    _ap_intent('Navigate: returning along the mining staircase', false);
    if(_ap_at_waypoint(pos(p), goal, 0.18),
        delete(route, length(route) - 1);
        _ap_trace(p, 'return_step_reached', goal);
        _ap_save(p);
        return(true)
    );
    if(!_ap_walkable(goal),
        below = goal + [0, -1, 0];
        if(goal:1 > p ~ 'y' && _ap_walkable(below),
            if(!_ap_at_waypoint(pos(p), below, 0.18),
                if(_ap_navigate(p, below), return(true))
            ,
                if(_ap_pillar(p, 'return'), return(true));
                if(_ap_pick_rank(p) >= 1 && _ap_mine_resource(p, 'stone'), return(true))
            )
        ,
            if(_ap_clear_passage(p, goal), return(true))
        );
        if(_ap_expand_route(p, goal), return(true));
        _ap_blocked('Blocked: the return route needs a safe passage or building blocks.');
        return(true)
    );
    if(!_ap_navigate(p, goal),
        if(_ap_expand_route(p, goal), return(true));
        _ap_blocked('Blocked: the mining escape route is no longer reachable.')
    );
    true
);

_ap_survey_start(p) -> (
    start = _ap_cell(p);
    if(!_ap_walkable(start) && _ap_try_escape(p), return());
    _ap_require(_ap_walkable(start), 'No safe standing position for navigation.');
    global_ap:'graph' = {start -> true};
    seen = global_ap:'navigation':'seen';
    for(keys(seen),
        if(_ap_horizontal_distance(_, global_ap:'home') > (_ap_search_limit() + 12) ^ 2, delete(seen, _)));
    put(seen, start, true);
    global_ap:'anchor' = start;
    if(!_ap_contains(global_ap:'searched', start), put(get(global_ap, 'searched'), null, start));
    global_ap:'station_choices' = [];
    global_ap:'survey' = {'queue' -> [start], 'index' -> 0, 'old_stations' -> copy(global_ap:'navigation':'workstations'),
        'old_farmland' -> copy(global_ap:'navigation':'farmland')};
    global_ap:'candidates' = [];
    global_ap:'forages' = [];
    global_ap:'shores' = {};
    global_ap:'banks' = {};
    global_ap:'till_sites' = null;
    global_ap:'ores' = [];
    global_ap:'mining_rejected' = {};
    global_ap:'ignored_items' = {};
    global_ap:'loot_started' = {};
    global_ap:'loot' = null;
    global_ap:'blocked' = {};
    global_ap:'seal_blocked' = {};
    global_ap:'litter_skip' = {};
    steps = global_ap:'blocked_steps';
    for(keys(steps), if(steps:_ <= tick_time(), delete(steps, _)));
    building = global_ap:'building_blocked';
    for(keys(building), if(building:_ <= tick_time(), delete(building, _)));
    global_ap:'retry_at' = 0
);

_ap_survey_tick(p) -> (
    _ap_intent('Navigate: surveying safe terrain', false);
    survey = global_ap:'survey';
    queue = survey:'queue';
    stations = global_ap:'navigation':'workstations';
    loop(24,
        if(survey:'index' >= length(queue) || length(queue) >= 512, break());
        here = queue:(survey:'index');
        survey:'index' += 1;
        for(_ap_neighbors(here),
            if(_ap_distance(_, global_ap:'anchor') <= 144 && !has(global_ap:'graph', _) && _ap_step_allowed(here, _),
                put(get(global_ap, 'graph'), _, true);
                put(get(global_ap, 'navigation', 'seen'), _, true);
                put(queue, null, _)
            )
        );
        if(first(global_ap_directions, _ap_bank_water(here + _)) != null, put(get(global_ap, 'shores'), here, true));
        if(first(global_ap_directions, _ap_fishing_water(here + _)) != null, put(get(global_ap, 'banks'), here, true));
        _ap_note_mine_entrance(p, here, survey);
        for([[0,0,0],[1,0,0],[-1,0,0],[0,0,1],[0,0,-1],[2,0,0],[-2,0,0],[0,0,2],[0,0,-2]],
            side = here + _;
            for([-1, 0, 1, 2],
                root = side + [0, _, 0];
                if(!loaded(root), continue());
                name = str(block(root));
                if(_ap_contains(global_ap_workstations, name), put(stations, root, name));
                if(name == 'farmland', _ap_note_farmland(root, null),
                    has(global_ap_crops, name) && str(block(root + [0, -1, 0])) == 'farmland',
                    _ap_note_farmland(root + [0, -1, 0], name));
                if(_ap_species(root) != null && _ap_soil(root + [0, -1, 0]) &&
                    !_ap_contains(global_ap:'candidates', root),
                    put(get(global_ap, 'candidates'), null, root)
                );
                if(_ap_food_block(root) != null && !_ap_contains(global_ap:'forages', root),
                    put(get(global_ap, 'forages'), null, root)
                );
                if(has(global_ap_ores, name) && !_ap_contains(global_ap:'ores', root),
                    put(get(global_ap, 'ores'), null, root)
                )
            )
        )
    );
    if(survey:'index' >= length(queue) || length(queue) >= 512,
        for(keys(stations),
            if(_ap_horizontal_distance(_, global_ap:'home') > (_ap_search_limit() + 12) ^ 2, delete(stations, _),
                loaded(_), name = str(block(_));
                if(_ap_contains(global_ap_workstations, name), put(stations, _, name), delete(stations, _)))
        );
        global_ap:'station_choices' = sort_key(filter(keys(stations), loaded(_) &&
            _ap_stance(p, _ + [0.5, 0.5, 0.5], 4.2, null) != null), _ap_distance(_ap_center(_), pos(p)));
        if(_ap_survey_farmland() || stations != survey:'old_stations', _ap_save(p));
        global_ap:'survey' = null;
        global_ap:'candidates' = sort_key(global_ap:'candidates', _ap_distance(_, pos(p)));
        return(false)
    );
    true
);

_ap_path(start, goal, graph) -> (
    queue = [start];
    parents = {start -> null};
    index = 0;
    while(index < length(queue) && !has(parents, goal), 512,
        here = queue:index;
        index += 1;
        for(_ap_neighbors(here),
            if(has(graph, _) && !has(parents, _) && _ap_step_allowed(here, _),
                put(parents, _, here);
                put(queue, null, _)
            )
        )
    );
    if(!has(parents, goal), return(null));
    path = [];
    here = goal;
    while(here != start, 512,
        put(path, null, here);
        here = parents:here
    );
    map(range(length(path)), path:(length(path) - 1 - _))
);

_ap_at_waypoint(here, cell, radius) ->
    abs(here:1 - cell:1) < 0.3 &&
        (here:0 - cell:0 - 0.5) ^ 2 + (here:2 - cell:2 - 0.5) ^ 2 < radius ^ 2;

// Position feedback trails velocity commands; braking over several ticks avoids reversing every tick.
_ap_walk_speed(distance, limit, ping) -> min(limit, distance / max(4, 4 + 3 * ceil(ping / 50)));

_ap_navigation_angles(here, cell, path) -> (
    ahead = if(length(path) > 0 && path:0 == cell, path:min(2, length(path) - 1), cell);
    delta = _ap_center(ahead) - here;
    // Keep the previous heading during tiny final-position corrections.
    if(delta:0 ^ 2 + delta:2 ^ 2 < 0.25, return(null));
    [-atan2(delta:0, delta:2), 0]
);

_ap_walk_step(p, cell) -> (
    if(!_ap_walkable(cell),
        if(!_ap_clear_passage(p, cell), _ap_recover(p, 'route obstructed; finding another path'));
        return(false)
    );
    // A fight or hunt keeps the view on the target while walking; otherwise it faces where it walks.
    combat = global_ap:'combat_tick' == tick_time();
    if(!global_ap:'moving' && !combat, global_ap:'look_target' = null);
    here = pos(p);
    target = _ap_center(cell);
    delta = target - here;
    horizontal = sqrt(delta:0 ^ 2 + delta:2 ^ 2);
    if(_ap_at_waypoint(here, cell, 0.06),
        _ap_halt(p);
        return(true)
    );
    if(abs(delta:1) > 1.3 || horizontal > 1.8,
        _ap_recover(p, 'displaced from the route; replanning');
        return(false)
    );
    if(!global_ap:'moving',
        global_ap:'stuck_pos' = here;
        global_ap:'stuck_since' = time()
    );
    if(_ap_distance(here, global_ap:'stuck_pos') > 0.09, global_ap:'stuck_pos' = here);
    // Only getting closer to the waypoint counts as progress; jumping in place against a step that cannot be
    // climbed moves the player but must still end in a blocked step.
    gap = sqrt(_ap_distance(here, target));
    if(!global_ap:'moving' || global_ap:'stuck_cell' != cell || gap < global_ap:'stuck_gap' - 0.1,
        global_ap:'stuck_cell' = cell;
        global_ap:'stuck_gap' = gap;
        global_ap:'stuck_since' = time()
    );
    if(time() - global_ap:'stuck_since' >= 5000,
        edge = [_ap_cell(p), cell];
        put(get(global_ap, 'blocked_steps'), edge, tick_time() + 400);
        global_ap:'blocked_step' = edge;
        _ap_recover(p, 'movement blocked; trying a new route');
        return(false)
    );
    velocity = p ~ 'motion';
    dy = if(delta:1 > 0.4 && p ~ 'on_ground', 0.42, velocity:1);
    limit = if(global_ap:'hunt' == null && !global_ap:'defending', 0.16, 0.24);
    speed = if(global_ap:'defending', min(limit, horizontal), _ap_walk_speed(horizontal, limit, p ~ 'ping'));
    direction = if(horizontal > 0.001, [delta:0 / horizontal, 0, delta:2 / horizontal], [0, 0, 0]);
    global_ap:'last_motion' = [direction:0 * speed, dy, direction:2 * speed];
    if(delta:1 > 0.4 && p ~ 'on_ground',
        global_ap:'jump_tick' = tick_time();
        _ap_trace(p, 'jump_requested', {'kind' -> 'step', 'target' -> cell})
    );
    modify(p, 'motion', global_ap:'last_motion');
    global_ap:'moving' = true;
    angles = _ap_navigation_angles(here, cell, global_ap:'path');
    if(angles != null && !combat, _ap_set_angles(p, angles));
    false
);

_ap_navigate(p, goal) -> (
    // An unchanged goal with no path left is only valid while still standing on it.
    if(global_ap:'goal' != goal ||
        (length(global_ap:'path') == 0 && !_ap_at_waypoint(pos(p), goal, 0.06)),
        path = _ap_path(_ap_cell(p), goal, global_ap:'graph');
        if(path == null, _ap_trace(p, 'no_route', {'requested_goal' -> goal}); return(false));
        if(length(path) == 0 && _ap_distance(pos(p), _ap_center(goal)) > 0.0036,
            put(path, null, goal)
        );
        previous = global_ap:'goal';
        global_ap:'path' = path;
        global_ap:'goal' = goal;
        global_ap:'stuck_pos' = pos(p);
        global_ap:'stuck_since' = time();
        _ap_trace(p, 'goal_selected', {'previous_goal' -> previous})
    );
    true
);

_ap_stance(p, target, reach, mined_block) -> (
    choices = filter(keys(global_ap:'graph'),
        _ap_distance(_ap_center(_) + [0, p ~ 'eye_height', 0], target) <= (reach - 0.1) ^ 2 &&
        (mined_block == null || _ != mined_block + [0, 1, 0]) &&
        !has(global_ap:'blocked', [target, _]) && _ap_walkable(_));
    if(length(choices) == 0, null, sort_key(choices, _ap_distance(_ap_center(_), pos(p))):0)
);

_ap_mining_stance(p, target, mined_block) -> (
    choices = filter(keys(global_ap:'graph'),
        _ap_box_distance(_ap_center(_) + [0, p ~ 'eye_height', 0], target, target + [1, 1, 1]) <= 20.25 &&
        (mined_block == null || _ != mined_block + [0, 1, 0]) &&
        !has(global_ap:'blocked', [target + [0.5, 0.5, 0.5], _]) && _ap_walkable(_));
    if(length(choices) == 0, null, sort_key(choices, _ap_distance(_ap_center(_), pos(p))):0)
);

_ap_approach(p, target, reach, mined_block) -> (
    if(_ap_distance(pos(p) + [0, p ~ 'eye_height', 0], target) <= reach * reach &&
        (mined_block == null || _ap_cell(p) != mined_block + [0, 1, 0]) &&
        !has(global_ap:'blocked', [target, _ap_cell(p)]),
        _ap_halt(p);
        return(true)
    );
    stance = _ap_stance(p, target, reach, mined_block);
    if(stance == null, return(false));
    if(!_ap_navigate(p, stance),
        put(get(global_ap, 'blocked'), [target, stance], true);
        return(false)
    );
    false
);

_ap_species(cell) -> (
    if(!loaded(cell), return(null));
    name = str(block(cell));
    first(global_ap_species, name == _ + '_log')
);

_ap_tree(root, nodes, eye_height) -> (
    species = _ap_species(root);
    if(species == null || block_state(root, 'axis') != 'y' ||
        !_ap_soil(root + [0, -1, 0]), return(null));
    log = species + '_log';
    queue = [root];
    seen = {root -> true};
    leaves = {};
    roots = [];
    index = 0;
    invalid = false;
    while(index < length(queue) && !invalid, 64,
        here = queue:index;
        index += 1;
        if(_ap_soil(here + [0, -1, 0]), put(roots, null, here));
        for(rect(here, 1, 1, 1),
            cell = pos(_);
            if(!loaded(cell), invalid = true; continue());
            name = str(_);
            if(name == 'bee_nest' || name == 'beehive', invalid = true);
            if(name == species + '_leaves' && block_state(_, 'persistent') == 'false', put(leaves, cell, true));
            if(name == log && !has(seen, cell),
                if(length(queue) >= 64 || abs(cell:0 - root:0) > 5 || abs(cell:2 - root:2) > 5 ||
                    cell:1 < root:1 - 1 || cell:1 > root:1 + 12,
                    invalid = true
                ,
                    put(seen, cell, true);
                    put(queue, null, cell)
                )
            )
        )
    );
    if(invalid || length(leaves) < 4 || !(length(roots) == 1 || length(roots) == 4), return(null));
    if(length(roots) == 4,
        xs = map(roots, _:0);
        zs = map(roots, _:2);
        if(max(xs) - min(xs) != 1 || max(zs) - min(zs) != 1 ||
            !all(roots, _:1 == root:1), return(null))
    );
    if(_ap_contains(['dark_oak', 'pale_oak'], species) && length(roots) != 4, return(null));
    // Never start felling a tree whose upper logs would need more than a short temporary pillar.
    if(!all(queue,
        target = _;
        first(nodes, _ap_box_distance(_ap_center(_) + [0, eye_height, 0], target, target + [1, 1, 1]) <= 20.25) != null ||
            first(nodes, _ap_horizontal_distance(_, target) <= 6.25 &&
                _ap_pillar_height(_, target, eye_height) != null) != null
    ), return(null));
    {
        'root' -> root, 'roots' -> roots, 'logs' -> queue, 'leaves' -> keys(leaves),
        'log' -> log, 'sapling' -> species + '_sapling', 'planted' -> [], 'scaffold' -> [],
        'dimension' -> current_dimension()
    }
);

// Temporary blocks needed under a stance for a log to come within reach (at most 8), or null.
_ap_pillar_height(base, log, eye_height) -> first(range(9),
    _ap_box_distance(_ap_center(base) + [0, _ + eye_height, 0], log, log + [1, 1, 1]) <= 17.64);

// Without a harvesting tool, vanilla can take 100 ticks per hardness point.
_ap_break_timeout(block_hardness) -> max(15000, block_hardness * 5000 + 10000);

_ap_soft_obstruction(cell) -> loaded(cell) &&
    (block_tags(cell, 'leaves') || (!blocks_movement(cell) && hardness(cell) <= 0.2));

_ap_safe_obstruction(p, cell, target) -> cell != target && _ap_soft_obstruction(cell) &&
    _ap_cell(p) != cell + [0, 1, 0] && _ap_safe_dig(p, cell, false);

_ap_drive_break(p, op) -> (
    ready = _ap_aim_hit(p, block(op:'target'), 4.5, op:'aim');
    if(ready && !op:'attacking',
        op:'attacking' = true;
        _ap_command(p, 'attack continuous')
    , !ready && op:'attacking',
        _ap_command(p, 'stop');
        op:'attacking' = false
    )
);

_ap_start_break(p, target, purpose, point, resume) -> (
    kind = first(['pickaxe', 'axe', 'shovel', 'hoe'], block_tags(target, 'mineable/' + _));
    slot = if(kind == 'pickaxe', _ap_pick_for(p, target), kind != null, _ap_tool(p, kind), null);
    if(slot == null, slot = _ap_find(p, _(stack) -> stack == null));
    if(slot == null && _ap_contains(['terrain', 'obstruction', 'scaffold', 'carve'], purpose), slot = p ~ 'selected_slot');
    _ap_equip(p, slot);
    _ap_halt(p);
    global_ap:'operation' = {
        'kind' -> 'break', 'target' -> target, 'expected' -> str(block(target)), 'aim' -> point,
        'purpose' -> purpose, 'since' -> time(), 'attacking' -> false, 'resume' -> resume
    };
    _ap_drive_break(p, global_ap:'operation');
    true
);

_ap_break(p, target, purpose) -> (
    point = target + [0.5, 0.5, 0.5];
    if(_ap_contains(['mine', 'terrain', 'scaffold', 'ore'], purpose),
        _ap_require(_ap_safe_dig(p, target, true), 'The mining target became unsafe.'));
    if(purpose == 'tunnel', _ap_require(_ap_tunnel_safe(target), 'The tunnel block became unsafe to mine.'));
    if(purpose == 'carve', _ap_require(_ap_carve_safe(p, target, _ap_carve_base(p)), 'The passage became unsafe to cut.'));
    // Only checked descents and temporary tree pillars may deliberately remove the player's support block.
    mined_block = if((purpose == 'terrain' && global_ap:'terrain' != null &&
        _ap_contains(['drop', 'descend'], global_ap:'terrain':'kind')) || purpose == 'scaffold', null, target);
    if(purpose == 'table', _ap_intent('Create tools: recovering crafting table', false),
        purpose == 'furnace', _ap_intent('Smelt: recovering furnace', false),
        purpose == 'terrain', _ap_intent('Navigate: clearing ' + str(block(target)), false),
        purpose == 'carve', _ap_intent('Navigate: cutting through ' + str(block(target)), false),
        purpose == 'mine', _ap_intent('Gather materials: mining ' + str(block(target)), false),
        purpose == 'food', _ap_intent('Gather food: harvesting ' + str(block(target)), false),
        purpose == 'farm', _ap_intent('Farm: clearing ' + str(block(target)), false),
        purpose == 'fuel', _ap_intent('Smelt: gathering leaf litter for fuel', false),
        purpose == 'scaffold', _ap_wood_intent('removing a temporary ' + str(block(target))),
        _ap_contains(['ore', 'tunnel'], purpose), _ap_mine_intent('mining ' + str(block(target))),
        _ap_wood_intent(if(purpose == 'leaves', 'clearing leaves', 'mining ' + str(block(target)))));
    here = _ap_cell(p);
    if((mined_block == null || here != mined_block + [0, 1, 0]) &&
        !has(global_ap:'blocked', [point, here]),
        aim = query(p, 'aim_target', block(target), 4.5);
        if(aim != null,
            if(aim:'visible', return(_ap_start_break(p, target, purpose, aim:'point', null)));
            blockers = filter(aim:'blockers', _ap_safe_obstruction(p, pos(_), target));
            for(sort_key(blockers, _ap_distance(pos(_), pos(p))),
                obstacle = pos(_);
                clearing = query(p, 'aim_target', block(obstacle), 4.5);
                if(clearing != null && clearing:'visible',
                    _ap_trace(p, 'mining_obstruction_selected', {'target' -> target, 'obstruction' -> obstacle});
                    return(_ap_start_break(p, obstacle, 'obstruction', clearing:'point',
                        {'target' -> target, 'expected' -> str(block(target)), 'purpose' -> purpose}))
                )
            )
        );
        if(_ap_box_distance(pos(p) + [0, p ~ 'eye_height', 0], target, target + [1, 1, 1]) <= 20.25,
            put(get(global_ap, 'blocked'), [point, here], true);
            // Kept across surveys, which clear the per-stance list, so a hidden block is not toured forever.
            sight = global_ap:'sight_failures';
            if(length(sight) < 1024, put(sight, target, if(has(sight, target), sight:target, 0) + 1));
            _ap_trace(p, 'mining_line_of_sight_blocked', {'target' -> target, 'stance' -> here})
        )
    );
    stance = _ap_mining_stance(p, target, mined_block);
    if(stance != null && !_ap_navigate(p, stance),
        put(get(global_ap, 'blocked'), [point, stance], true));
    false
);

_ap_resume_break(p, root) -> (
    if(str(block(root:'target')) != root:'expected',
        _ap_trace(p, 'mining_parent_changed', root);
        return()
    );
    if(!_ap_break(p, root:'target', root:'purpose') && length(global_ap:'path') == 0,
        _ap_recover(p, 'No safe reachable mining view remains.'))
);

// Farmland and paths are 15/16 tall; clicks must land on their actual top face.
_ap_top_face(cell) -> if(_ap_contains(['farmland', 'dirt_path'], str(block(cell))), 0.9375, 1);

// Whether the player's body reaches into a cell; Minecraft refuses to place a solid block there.
_ap_body_in(p, cell) -> (
    here = pos(p);
    half = (p ~ 'width') / 2 + 0.001;
    here:0 + half > cell:0 && here:0 - half < cell:0 + 1 &&
        here:2 + half > cell:2 && here:2 - half < cell:2 + 1 &&
        here:1 + (p ~ 'height') > cell:1 && here:1 < cell:1 + 1
);

// Steps to the middle of the standing cell when the player's body overlaps a cell about to be filled.
_ap_clear_of(p, cell) -> (
    if(!_ap_body_in(p, cell), return(false));
    here = _ap_cell(p);
    if(here == cell || here + [0, 1, 0] == cell || !_ap_walkable(here), return(false));
    if(global_ap:'goal' != here, _ap_trace(p, 'placement_step_back', {'cell' -> cell, 'stance' -> here}));
    _ap_navigate(p, here)
);

_ap_use_block(p, clicked, result_pos, expected, purpose, slot) -> (
    opening = _ap_contains(['open', 'open_furnace', 'open_chest'], purpose);
    top = _ap_top_face(clicked);
    point = clicked + if(opening, [0.5, 0.5, 0.5], [0.5, top - 0.01, 0.5]);
    // Never till the soil under the stance used to reach it, nor place a chest into the cell being stood in.
    if(!_ap_approach(p, point, 4.2, if(_ap_contains(['till', 'chest'], purpose), clicked, null)), return(false));
    if(_ap_contains(['table', 'furnace', 'chest'], purpose) && _ap_clear_of(p, result_pos), return(true));
    if(purpose == 'plant', _ap_wood_intent('replanting saplings'),
        _ap_contains(['chest', 'open_chest'], purpose),
        _ap_mine_intent(if(opening, 'opening the spoils chest', 'placing a chest for spoils')),
        _ap_intent(if(purpose == 'torch', 'Light: placing a torch', purpose == 'pillar', 'Navigate: placing a support block',
            purpose == 'sow', 'Farm: planting ' + expected, purpose == 'till', 'Farm: tilling soil near water',
            opening, 'Workstation: opening ' + expected, 'Workstation: placing ' + expected), false));
    if(!_ap_aim(p, point), return(true));
    hit = query(p, 'trace', 4.5, 'blocks', 'exact');
    if(!_ap_trace_block(p, clicked) ||
        (!opening && (hit == null || abs(hit:1 - clicked:1 - top) > 0.01)),
        put(get(global_ap, 'blocked'), [point, _ap_cell(p)], true);
        return(false)
    );
    item = if(slot != null, _ap_inventory(p):slot:0, null);
    if(slot != null, _ap_equip(p, slot));
    global_ap:'operation' = {
        'kind' -> purpose, 'target' -> clicked, 'result' -> result_pos, 'item' -> item,
        'expected' -> expected, 'since' -> time(), 'dimension' -> p ~ 'dimension'
    };
    _ap_command(p, 'use once');
    true
);

_ap_skip_station(p, cell, reason) -> (
    global_ap:'station_choices' = filter(global_ap:'station_choices', _ != cell);
    _ap_trace(p, 'workstation_skipped', {'pos' -> cell, 'reason' -> reason})
);

_ap_open_station(p, cell, name, owned) -> (
    if(_ap_use_block(p, cell, cell, name, if(name == 'furnace', 'open_furnace', 'open'), null) ||
        length(global_ap:'path') > 0, return());
    if(!owned,
        if(_ap_stance(p, cell + [0.5, 0.5, 0.5], 4.2, null) == null,
            _ap_skip_station(p, cell, 'no reachable interaction position'));
        return()
    );
    if(global_ap:'operation' != null || global_ap:'terrain' != null || _ap_return_surface(p), return());
    _ap_station_towards(p, cell, name)
);

// Heads back to a placed station like any other target, cutting a way through if needed. One that stays out of
// reach is given up after three blocked tries, so a new one can be made instead of retrying forever.
_ap_station_towards(p, cell, name) -> (
    before = global_ap:'retry_at';
    _ap_towards(p, _ap_center(cell) + [0, 0.5, 0], 'the placed ' + name);
    if(global_ap:'retry_at' > before,
        tries = if(global_ap:'station_tries' == null, 1, global_ap:'station_tries' + 1);
        global_ap:'station_tries' = tries;
        if(tries >= 3,
            global_ap:'station_tries' = 0;
            if(name == 'furnace', global_ap:'furnace_owned' = false; global_ap:'furnace' = null,
                global_ap:'table_owned' = false; global_ap:'table' = null);
            _ap_trace(p, 'owned_station_abandoned', {'pos' -> cell, 'name' -> name});
            _ap_save(p)
        )
    , global_ap:'station_tries' = 0)
);

// Picks a placed crafting table or furnace back up, walking or cutting back to it when it is out of view.
_ap_recover_station(p, name) -> (
    cell = if(name == 'furnace', global_ap:'furnace', global_ap:'table');
    purpose = if(name == 'furnace', 'furnace', 'table');
    if(cell == null, return(false));
    // A furnace dug out by hand drops nothing. Without a pickaxe that can take it, one is made first from what is
    // carried; if that is impossible, the furnace is left standing (still known as a workstation to borrow) rather
    // than destroyed.
    level = if(loaded(cell), _ap_dig_level(cell), null);
    if(level != null && level >= 1 && _ap_harvest_rank(p) < level,
        item = _ap_replacement_pickaxe(p);
        if(item != null && _ap_craft_item(p, item), return(true));
        _ap_trace(p, 'station_left', {'station' -> name, 'at' -> cell, 'why' -> 'no pickaxe to take it with'});
        if(name == 'furnace', global_ap:'furnace_owned' = false, global_ap:'table_owned' = false);
        global_ap:'need_fuel' = false;
        _ap_save(p);
        return(false)
    );
    if(_ap_break(p, cell, purpose) || length(global_ap:'path') > 0 ||
        global_ap:'operation' != null || global_ap:'terrain' != null, return(true));
    _ap_station_towards(p, cell, name);
    true
);

_ap_operation_tick(p) -> (
    op = global_ap:'operation';
    if(op == null, return(false));
    kind = op:'kind';
    done = false;
    if(kind == 'break',
        if(op:'resume' != null && str(block(op:'resume':'target')) != op:'resume':'expected',
            _ap_command(p, 'stop');
            global_ap:'operation' = null;
            _ap_trace(p, 'mining_parent_changed', op:'resume');
            return(true)
        );
        done = str(block(op:'target')) != op:'expected';
        if(!done,
            if(_ap_contains(['mine', 'terrain', 'scaffold', 'ore'], op:'purpose'),
                _ap_require(_ap_safe_dig(p, op:'target', op:'purpose' == 'scaffold' ||
                    (global_ap:'terrain' != null && _ap_contains(['drop', 'descend'], global_ap:'terrain':'kind'))),
                    'The mining target became unsafe.')
            );
            if(op:'purpose' == 'tunnel',
                _ap_require(_ap_tunnel_safe(op:'target'), 'The tunnel block became unsafe to mine.'));
            if(op:'purpose' == 'carve',
                _ap_require(_ap_carve_safe(p, op:'target', _ap_carve_base(p)), 'The passage became unsafe to cut.'));
            if(op:'purpose' == 'obstruction',
                _ap_require(_ap_safe_obstruction(p, op:'target', op:'resume':'target'),
                    'The mining obstruction became unsafe to clear.'));
            limit = _ap_break_timeout(hardness(op:'target'));
            _ap_require(time() - op:'since' < limit, 'Mining made no progress; the block may be protected.');
            aim = query(p, 'aim_target', block(op:'target'), 4.5, op:'aim');
            if(aim == null || !aim:'visible',
                _ap_command(p, 'stop');
                global_ap:'operation' = null;
                _ap_trace(p, 'mining_view_changed', {'target' -> op:'target'});
                _ap_resume_break(p, if(op:'resume' != null, op:'resume',
                    {'target' -> op:'target', 'expected' -> op:'expected', 'purpose' -> op:'purpose'}));
                return(true)
            );
            op:'aim' = aim:'point';
            _ap_drive_break(p, op);
            // The camera has settled on the aim point but the cursor lands on another block (a point on a
            // shared edge): give up this view rather than waiting for the timeout and choosing it again.
            settled = !op:'attacking' && global_ap:'look_target' != null &&
                _ap_near_angles(global_ap:'expected', global_ap:'look_target', 0.01);
            op:'unready' = if(settled, if(op:'unready' == null, 1, op:'unready' + 1), 0);
            if(op:'unready' > 20,
                _ap_command(p, 'stop');
                global_ap:'operation' = null;
                put(get(global_ap, 'blocked'), [op:'target' + [0.5, 0.5, 0.5], _ap_cell(p)], true);
                _ap_trace(p, 'mining_aim_missed', {'target' -> op:'target', 'aim' -> op:'aim', 'stance' -> _ap_cell(p)});
                _ap_resume_break(p, if(op:'resume' != null, op:'resume',
                    {'target' -> op:'target', 'expected' -> op:'expected', 'purpose' -> op:'purpose'}));
                return(true)
            )
        )
    , kind == 'eat',
        done = p ~ 'hunger' > op:'hunger';
        _ap_require(done || time() - op:'since' < 8000, 'Eating made no progress.')
    , kind == 'open_chest',
        s = current_screen(p);
        done = _ap_contains(['generic_9x3', 'generic_9x6'], screen_property(s, 'type'));
        if(done, global_ap:'chest_screen' = s; global_ap:'chest_pos' = op:'target');
        if(!done && time() - op:'since' >= 3000,
            // A blocked lid or a missing chest: use or place another one.
            _ap_mine_chest_full(p, op:'target', 'menu did not open');
            global_ap:'operation' = null;
            return(true)
        )
    , kind == 'seal',
        done = loaded(op:'result') && str(block(op:'result')) == op:'expected';
        if(!done && time() - op:'since' >= 3000,
            put(get(global_ap, 'unsealable'), op:'result', true);
            _ap_trace(p, 'seal_failed', {'cell' -> op:'result', 'support' -> op:'target', 'face' -> op:'face'});
            global_ap:'operation' = null;
            global_ap:'next_work' = tick_time() + 2;
            return(true)
        )
    , _ap_contains(['open', 'open_furnace'], kind),
        s = current_screen(p);
        done = screen_property(s, 'type') == if(kind == 'open', 'crafting', 'furnace');
        if(done,
            if(kind == 'open', global_ap:'craft_screen' = s,
                global_ap:'furnace_screen' = s; global_ap:'furnace_screen_pos' = op:'target')
        );
        if(!done && time() - op:'since' >= 3000 &&
            !global_ap:(if(kind == 'open', 'table_owned', 'furnace_owned')),
            _ap_skip_station(p, op:'target', 'menu did not open');
            global_ap:'operation' = null;
            return(true)
        );
        _ap_require(done || time() - op:'since' < 3000, 'Could not open the workstation.')
    , kind == 'torch',
        done = loaded(op:'result') && str(block(op:'result')) == 'torch';
        if(done, global_ap:'next_light' = tick_time() + 20,
            time() - op:'since' >= 3000,
            put(get(global_ap, 'blocked'), [op:'target' + [0.5, 0.99, 0.5], _ap_cell(p)], true);
            _ap_trace(p, 'torch_placement_failed', op:'result');
            global_ap:'operation' = null;
            global_ap:'next_light' = tick_time() + 20
        )
    , kind == 'forage',
        done = _ap_food_block(op:'target') == null;
        if(!done && time() - op:'since' >= 3000,
            put(get(global_ap, 'ignored_food'), op:'target', true);
            logger('warn', '[autoplay] Cannot harvest food at ' + str(op:'target') + '; trying another source.');
            done = true
        )
    , _ap_contains(['sow', 'till'], kind),
        // Crops need light and tilling needs open air; skip the plot for a while instead of recovering.
        done = loaded(op:'result') && str(block(op:'result')) == op:'expected';
        if(!done && time() - op:'since' >= 3000,
            _ap_skip_farm(op:'target');
            _ap_trace(p, 'farm_action_failed', {'kind' -> kind, 'target' -> op:'target', 'expected' -> op:'expected'});
            global_ap:'operation' = null;
            global_ap:'next_work' = tick_time() + 2;
            return(true)
        )
    ,
        done = str(block(op:'result')) == op:'expected';
        _ap_require(done || time() - op:'since' < 3000, 'Placement failed; the location may be occupied or protected.')
    );
    if(done,
        _ap_command(p, 'stop');
        _ap_record_placement(p);
        global_ap:'operation' = null;
        if(op:'resume' != null,
            _ap_trace(p, 'mining_obstruction_cleared', {'target' -> op:'resume':'target', 'obstruction' -> op:'target'});
            _ap_resume_break(p, op:'resume');
            return(true)
        );
        if(kind == 'plant',
            put(get(global_ap, 'tree', 'planted'), null, op:'result');
            _ap_save(p)
        );
        if(kind == 'till',
            put(get(global_ap, 'navigation', 'farmland'), op:'target', ['', true]);
            global_ap:'till_sites' = null;
            _ap_trace(p, 'farmland_tilled', op:'target');
            _ap_save(p)
        );
        if(kind == 'sow',
            farmland = global_ap:'navigation':'farmland';
            put(farmland, op:'target', [op:'expected', has(farmland, op:'target') && bool(farmland:(op:'target'):1)]);
            _ap_trace(p, 'crop_planted', {'farmland' -> op:'target', 'crop' -> op:'expected'});
            _ap_save(p)
        );
        // A recovered station frees its cell, which may be a way the survey did not know.
        if(kind == 'break' && op:'purpose' == 'table', global_ap:'table_owned' = false; _ap_survey_start(p));
        if(kind == 'break' && op:'purpose' == 'furnace',
            global_ap:'furnace_owned' = false; global_ap:'furnace' = null; _ap_survey_start(p));
        if(kind == 'break' && op:'purpose' == 'mine',
            _ap_trace(p, 'mining_block_finished', {'target' -> op:'target', 'block' -> op:'expected'});
            global_ap:'mining_target' = null;
            _ap_survey_start(p)
        );
        if(kind == 'break' && op:'purpose' == 'ore', _ap_mine_ore_done(p, op));
        if(kind == 'chest', _ap_mine_chest_placed(p, op:'result'));
        if(kind == 'seal', _ap_trace(p, 'opening_sealed', {'cell' -> op:'result', 'block' -> op:'expected'}));
        global_ap:'next_work' = tick_time() + 2
    );
    true
);

_ap_craft_plan(stacks, ingredients) -> (
    counts = map(stacks, if(_ == null, 0, _:1));
    plan = [];
    for(ingredients,
        variants = _;
        if(variants == null,
            put(plan, null, null)
        ,
            slot = first(range(length(stacks)),
                counts:_ > 0 && _ap_contains(variants, stacks:_:0));
            if(slot == null, return(null));
            counts:slot = counts:slot - 1;
            put(plan, null, slot)
        )
    );
    plan
);

_ap_craft(p, item) -> (
    s = current_screen(p);
    grid = screen_property(s, 'crafting_grid');
    _ap_require(grid != null && screen_property(s, 'cursor') == null &&
        all(grid:'slots', inventory_get(s, _) == null), 'Crafting would disturb items already in a menu.');
    recipes = recipe_data(item);
    _ap_require(recipes != null, 'No crafting recipe is available for ' + item + '.');
    recipe = first(recipes,
        (_:2:0 == 'shapeless' && length(_:1) <= length(grid:'slots')) ||
        (_:2:0 == 'shaped' && _:2:1 <= grid:'width' && _:2:2 <= grid:'height'));
    if(recipe == null, return(false));
    plan = _ap_craft_plan(_ap_inventory(p), recipe:1);
    if(plan == null, return(false));
    _ap_intent('Craft: ' + item, false);
    for(plan,
        source_slot = _;
        if(source_slot != null,
            offset = if(recipe:2:0 == 'shaped',
                floor(_i / recipe:2:1) * grid:'width' + _i % recipe:2:1, _i);
            target = grid:'slots':offset;
            source = _ap_slot(s, source_slot);
            _ap_menu_action(s, 'pickup', {'slot' -> source});
            _ap_menu_action(s, 'pickup', {'slot' -> target, 'button' -> 1});
            if(screen_property(s, 'cursor') != null, _ap_menu_action(s, 'pickup', {'slot' -> source}));
            _ap_require(inventory_get(s, target) != null && inventory_get(s, target):1 == 1 &&
                screen_property(s, 'cursor') == null, 'Crafting ingredient transfer failed.')
        )
    );
    output = inventory_get(s, grid:'result_slot');
    _ap_require(output != null && output:0 == item, 'The crafting recipe did not produce the expected item.');
    before = _ap_count(p, item);
    _ap_menu_action(s, 'quick_move', {'slot' -> grid:'result_slot'});
    _ap_require(_ap_count(p, item) == before + output:1 &&
        all(grid:'slots', inventory_get(s, _) == null), 'Crafting result could not be collected.');
    true
);

_ap_close_crafting() -> (
    s = global_ap:'craft_screen';
    if(s != null && screen_property(s, 'open'),
        global_ap:'menu_busy' = true;
        close_screen(s);
        global_ap:'menu_busy' = false
    );
    global_ap:'craft_screen' = null
);

_ap_make_planks(p) -> (
    slot = _ap_find(p, _(stack) -> stack != null && first(global_ap_species, stack:0 == _ + '_log') != null);
    if(slot == null, return(false));
    species = first(global_ap_species, _ap_inventory(p):slot:0 == _ + '_log');
    _ap_require(_ap_craft(p, species + '_planks'), 'Could not craft planks from the collected wood.');
    true
);

_ap_torch_target() -> if(_ap_mining_focus(), global_ap_mine_torches, global_ap_torch_reserve);
_ap_torch_batches(p) -> max(0, ceil((_ap_torch_target() - _ap_count(p, 'torch')) / 4));

_ap_make_torches(p) -> (
    if(_ap_torch_batches(p) == 0, return(false));
    if(_ap_resource_count(p, 'coal') == 0,
        // Keep one log as input; the other makes enough planks for both fuel and sticks.
        if(_ap_count(p, 'stick') == 0 && _ap_has_station(p, 'furnace', 'furnace_owned'),
            stacks = _ap_inventory(p);
            if(first(stacks, _ != null && item_tags(_:0, 'planks')) == null &&
                reduce(stacks, _a + if(_ != null && item_tags(_:0, 'logs_that_burn'), _:1, 0), 0) >= 2,
                return(_ap_make_planks(p)))
        );
        return(false)
    );
    if(_ap_count(p, 'stick') == 0, return(_ap_craft(p, 'stick') || _ap_make_planks(p)));
    _ap_require(_ap_craft(p, 'torch'), 'Could not craft torches from coal or charcoal and a stick.');
    true
);

// Monsters only spawn where block light is 0. Underground, where no sky light reaches, any torch light is enough,
// so torches end up about a dozen blocks apart; under the sky, night darkness (level 7 or below) still counts.
_ap_dark(cell) -> if(sky_light(cell) == 0, block_light(cell) == 0, effective_light(cell) <= global_ap_dark_light);

_ap_light_tick(p) -> (
    if(tick_time() < global_ap:'next_light' || !(p ~ 'on_ground'), return(false));
    here = _ap_cell(p);
    site = here;
    if(!_ap_dark(here),
        site = global_ap:'path':0;
        if(site == null || !loaded(site) || _ap_distance(here, site) > 3 || !_ap_dark(site),
            global_ap:'next_light' = tick_time() + 8;
            return(false)
        )
    );
    slot = _ap_find(p, _(stack) -> stack != null && stack:0 == 'torch');
    if(slot == null,
        global_ap:'next_light' = tick_time() + 10;
        return(length(filter(_ap_inventory(p), _ == null)) > 0 && _ap_make_torches(p))
    );
    eye = pos(p) + [0, p ~ 'eye_height', 0];
    // Never at its own feet: a torch there would be in the way of pillaring up or breaking the block underfoot.
    for(filter([... map(global_ap_directions, site + _), site], _ != here),
        cell = _;
        floor_cell = cell + [0, -1, 0];
        point = floor_cell + [0.5, 0.99, 0.5];
        if(loaded(cell) && air(cell) && _ap_dark(cell) &&
            !_ap_contains(global_ap:'tree':'roots', cell) && _ap_safe_floor(floor_cell) &&
            (_ap_food_surface(block(floor_cell)) || _ap_contains(global_ap_building, str(block(floor_cell))) ||
                has(global_ap_ores, str(block(floor_cell))) || block_tags(floor_cell, 'stone_bricks') ||
                block_tags(floor_cell, 'terracotta') || block_tags(floor_cell, 'wool')) &&
            first(global_ap:'pending_trees', _:'dimension' == current_dimension() && _ap_contains(_:'roots', cell)) == null &&
            _ap_distance(eye, point) <= 4.2 ^ 2 && !has(global_ap:'blocked', [point, here]) &&
            _ap_use_block(p, floor_cell, cell, 'torch', 'torch', slot), return(true))
    );
    global_ap:'next_light' = tick_time() + 20;
    false
);

_ap_tools_tick(p) -> _ap_table_upkeep(p) || _ap_craft_item(p, _ap_next_craft(p));

_ap_table_upkeep(p) -> (
    if(global_ap:'table_owned' && (global_ap:'table_dimension' != current_dimension() || !loaded(global_ap:'table')),
        if(global_ap:'table_dimension' == current_dimension() && _ap_return_surface(p), return(true));
        _ap_blocked('Blocked: return to the owned crafting table before continuing.');
        return(true)
    );
    if(global_ap:'table_dimension' != current_dimension() ||
        (global_ap:'table' != null && (!loaded(global_ap:'table') ||
            str(block(global_ap:'table')) != 'crafting_table')),
        global_ap:'table' = null;
        global_ap:'table_owned' = false;
        global_ap:'table_dimension' = current_dimension()
    );
    false
);

// Crafts one item, placing, opening and finally recovering a crafting table when the recipe needs one.
_ap_craft_item(p, item) -> (
    if(item == null,
        _ap_close_crafting();
        if(global_ap:'table_owned', return(_ap_recover_station(p, 'crafting_table')));
        return(false)
    );
    table = if(global_ap:'table_owned', global_ap:'table', _ap_nearby_station('crafting_table'));
    kind = first([... global_ap_equipment, 'hoe', ... keys(global_ap_armor)], (item ~ ('_' + _ + '$')) != null);
    material = first(keys(global_ap_tools), (item ~ ('^' + _ + '_')) != null);
    _ap_intent(if(_ap_contains(['bread', 'bowl'], item), 'Prepare food: ', kind == 'hoe', 'Prepare farm: ',
        item == 'chest', 'Prepare mining: ', 'Upgrade equipment: ') + 'preparing ' + item, false);
    stacks = _ap_inventory(p);
    planks = reduce(stacks, _a + if(_ != null && item_tags(_:0, 'planks'), _:1, 0), 0);
    stones = reduce(stacks, _a + if(_ != null && item_tags(_:0, 'stone_tool_materials'), _:1, 0), 0);
    heads = if(item == 'furnace', 8, has(global_ap_armor, kind), global_ap_armor:kind:1,
        kind == 'sword' || kind == 'hoe', 2, 3);
    sticks = if(_ap_contains([... global_ap_equipment, 'hoe'], kind), if(kind == 'sword', 1, 2), 0);
    if((item == 'furnace' || material == 'stone') && stones < heads, return(false));
    if(_ap_contains(['iron', 'copper'], material) && _ap_count(p, material + '_ingot') < heads, return(false));
    if(item == 'shield' && _ap_count(p, 'iron_ingot') < 1, return(false));
    needed = if(material == 'wooden', heads, item == 'bowl', 3, item == 'chest', 8, item == 'shield', 6, 0) +
        if(_ap_count(p, 'stick') < sticks, 2, 0) +
        if(table == null && _ap_count(p, 'crafting_table') == 0, 4, 0);
    if(planks < needed, return(_ap_make_planks(p)));
    if(_ap_count(p, 'stick') < sticks,
        _ap_require(_ap_craft(p, 'stick'), 'Could not craft sticks.');
        return(true)
    );
    if(global_ap:'craft_screen' != null,
        _ap_require(_ap_craft(p, item), 'Could not craft ' + item + '.');
        _ap_close_crafting();
        return(true)
    );
    if(table != null,
        _ap_open_station(p, table, 'crafting_table', global_ap:'table_owned');
        return(true)
    );
    if(_ap_count(p, 'crafting_table') == 0,
        _ap_require(_ap_craft(p, 'crafting_table'), 'Could not craft a crafting table.');
        return(true)
    );
    target = _ap_station_spot(p);
    if(target == null, return(true));
    _ap_use_block(p, target + [0, -1, 0], target, 'crafting_table', 'table',
        _ap_find(p, _(stack) -> stack != null && stack:0 == 'crafting_table'));
    op = global_ap:'operation';
    if(op != null && op:'kind' == 'table' && op:'result' == target,
        global_ap:'table' = target;
        global_ap:'table_owned' = true
    );
    true
);

// Right-clicking these opens or toggles them instead of placing a block on their top face.
_ap_interactive(cell) -> loaded(cell) && (block_data(cell) != null ||
    _ap_contains([... global_ap_workstations, 'smithing_table', 'cartography_table', 'loom', 'stonecutter',
        'grindstone', 'anvil', 'chipped_anvil', 'damaged_anvil', 'note_block', 'lever', 'composter',
        'respawn_anchor', 'cake'], str(block(cell))) ||
    block_tags(cell, 'doors') || block_tags(cell, 'trapdoors') || block_tags(cell, 'fence_gates') ||
    block_tags(cell, 'buttons') || block_tags(cell, 'beds'));

// A block placed into a walkable cell must not cut the surveyed area apart: the cell's walkable
// neighbours still have to reach each other around it, so a station never closes the only way out.
_ap_spot_keeps_paths(cell) -> (
    graph = global_ap:'graph';
    around = filter(_ap_neighbors(cell), has(graph, _));
    if(length(around) <= 1, return(true));
    queue = [around:0];
    seen = {around:0 -> true};
    index = 0;
    while(index < length(queue) && index < 96, 96,
        for(_ap_neighbors(queue:index),
            if(_ != cell && has(graph, _) && !has(seen, _), put(seen, _, true); put(queue, null, _)));
        index += 1
    );
    all(around, has(seen, _))
);

_ap_station_spot(p) -> (
    here = _ap_cell(p);
    places = filter(keys(global_ap:'graph'), air(_) && _ap_walkable(_) && _ != here && _ != global_ap:'home' &&
        !_ap_interactive(_ + [0, -1, 0]) &&
        !_ap_contains(global_ap:'tree':'roots', _) && !_ap_contains(global_ap:'mining_route', _) &&
        _ap_distance(_ap_center(_), pos(p)) < 256);
    for(slice(sort_key(places, _ap_distance(_ap_center(_), pos(p))), 0, min(8, length(places))),
        if(_ap_spot_keeps_paths(_), return(_)));
    // A freshly dug alcove beside the player was solid before, so filling it never closes a path.
    for(global_ap_directions,
        cell = here + _;
        if(!_ap_contains(global_ap:'mining_route', cell) && cell != global_ap:'home' &&
            _ap_safe_floor(cell + [0, -1, 0]) && !_ap_interactive(cell + [0, -1, 0]) &&
            _ap_begin_terrain(p, [cell + [0, 1, 0], cell], null, 'clear'), return(null))
    );
    // Boxed in, possibly by its own crafting table: take the table back to free the way.
    table = global_ap:'table';
    if(global_ap:'table_owned' && global_ap:'craft_screen' == null && table != null && loaded(table) &&
        _ap_box_distance(pos(p) + [0, p ~ 'eye_height', 0], table, table + [1, 1, 1]) <= 20.25,
        _ap_trace(p, 'station_spot_unavailable', {'action' -> 'recover table', 'table' -> table});
        _ap_break(p, table, 'table');
        return(null)
    );
    if(_ap_expand_route(p, null), return(null));
    _ap_trace(p, 'station_spot_unavailable', {'action' -> 'blocked', 'graph' -> length(global_ap:'graph')});
    _ap_blocked('Blocked: no safe space for a workstation without blocking the way out');
    null
);

_ap_close_furnace() -> (
    // Container menus share this reset: every caller wants the player back in the plain inventory.
    _ap_close_chest();
    s = global_ap:'furnace_screen';
    if(s != null && screen_property(s, 'open'),
        global_ap:'menu_busy' = true;
        close_screen(s);
        global_ap:'menu_busy' = false
    );
    global_ap:'furnace_screen' = null;
    global_ap:'furnace_screen_pos' = null
);

_ap_smelt_result(item) -> if(has(global_ap_smelts, item), global_ap_smelts:item,
    item_tags(item, 'logs_that_burn'), 'charcoal', null);

_ap_smelt_choice(p) -> (
    stacks = _ap_inventory(p);
    slots = filter(range(length(stacks)), stack = stacks:_; stack != null && has(global_ap_smelts, stack:0));
    // Below ground the carried logs are the stick reserve, not charcoal.
    if((length(slots) == 0 || _ap_count(p, 'torch') == 0) && _ap_resource_count(p, 'coal') < _ap_torch_batches(p) &&
        !_ap_mine_below(),
        log_stack = first(stacks, _ != null && item_tags(_:0, 'logs_that_burn'));
        if(log_stack != null, return([log_stack:0, 'charcoal']))
    );
    if(length(slots) == 0, return(null));
    slot = sort_key(slots, item = stacks:_:0;
        if(has(global_ap_food, item), 0, global_ap_smelts:item == 'iron_ingot', 1, 2)):0;
    input = stacks:slot:0;
    [input, global_ap_smelts:input]
);

// Furnace fuel, best first, in items smelted per piece: leaf litter (0.5) has no other use; coal or charcoal (8)
// when the batch uses most of it and the torch reserve is untouched; planks (1.5); then logs are turned into
// planks first, since one log makes four planks (6 items) instead of burning as 1.5; any spare coal last.
// Returns [slot, pieces] for the given number of items still to smelt, or [slot, 0] when logs must become planks.
_ap_fuel_choice(p, remaining) -> (
    stacks = _ap_inventory(p);
    batches = _ap_torch_batches(p);
    spare_carbon = _ap_resource_count(p, 'coal') - batches;
    litter = _ap_find(p, _(stack) -> stack != null && stack:0 == 'leaf_litter');
    if(litter != null, return([litter, min(stacks:litter:1, ceil(remaining * 2))]));
    carbon = _ap_find(p, _(stack) -> stack != null && _ap_contains(['coal', 'charcoal'], stack:0));
    if(carbon != null && spare_carbon > 0 && remaining >= 6,
        return([carbon, min(stacks:carbon:1, spare_carbon, ceil(remaining / 8))]));
    planks = _ap_find(p, _(stack, outer(batches)) -> stack != null && item_tags(stack:0, 'planks') &&
        !item_tags(stack:0, 'non_flammable_wood') && (batches > 0 || stack:1 > 4));
    if(planks != null,
        usable = stacks:planks:1 - if(batches > 0, 0, 4);
        return([planks, max(1, min(usable, ceil(remaining / 1.5)))])
    );
    logs = _ap_find(p, _(stack, outer(batches)) -> stack != null && item_tags(stack:0, 'logs_that_burn') &&
        (batches > 0 || stack:1 > 2));
    if(logs != null, return([logs, 0]));
    if(carbon != null && spare_carbon > 0, [carbon, 1], null)
);

_ap_fuel_slot(p) -> (
    choice = _ap_fuel_choice(p, 1);
    if(choice == null, null, choice:0)
);

// True when the next fuel would be wood (or nothing), so free leaf litter nearby is worth fetching first.
_ap_wood_fuel_only(p) -> (
    choice = _ap_fuel_choice(p, 8);
    choice == null || !_ap_contains(['leaf_litter', 'coal', 'charcoal'], _ap_inventory(p):(choice:0):0)
);

_ap_litter_cells(p, radius) -> filter(keys(global_ap:'graph'),
    !has(global_ap:'litter_skip', _) && loaded(_) && str(block(_)) == 'leaf_litter' &&
        _ap_distance(_ap_center(_), pos(p)) <= radius * radius);

// Leaf litter breaks instantly and has no other use, so it is gathered before burning wood or coal.
_ap_gather_litter(p, radius) -> (
    if(_ap_count(p, 'leaf_litter') >= 32, return(false));
    cells = _ap_litter_cells(p, radius);
    for(slice(sort_key(cells, _ap_distance(_ap_center(_), pos(p))), 0, min(4, length(cells))),
        if(_ap_break(p, _, 'fuel') || length(global_ap:'path') > 0, return(true));
        put(get(global_ap, 'litter_skip'), _, true)
    );
    false
);

// How many of the chosen input go in at once: all raw food or ore (up to a stack), and for charcoal the
// missing coal, keeping back logs to make plank fuel when nothing better is carried.
_ap_smelt_batch(p, choice) -> (
    count = _ap_count(p, choice:0);
    if(choice:1 != 'charcoal', return(min(64, count)));
    wanted = max(1, _ap_torch_batches(p) - _ap_resource_count(p, 'coal'));
    other = _ap_count(p, 'leaf_litter') * 0.5 +
        reduce(_ap_inventory(p), _a + if(_ != null && item_tags(_:0, 'planks') &&
            !item_tags(_:0, 'non_flammable_wood'), _:1 * 1.5, 0), 0);
    batch = min(wanted, count);
    while(batch > 1 && other + (count - batch) * 6 < batch, 64, batch = batch - 1);
    batch
);

// Moves up to count items into a menu slot, whole stacks at a time where possible.
_ap_transfer(p, s, item, target, count) -> (
    moved = 0;
    while(moved < count, 64,
        slot = _ap_find(p, _(stack, outer(item)) -> stack != null && stack:0 == item);
        if(slot == null, break());
        stack = _ap_inventory(p):slot;
        before = inventory_get(s, target);
        held = if(before == null, 0, before:1);
        if(stack:1 <= count - moved && held + stack:1 <= 64,
            source = _ap_slot(s, slot);
            _ap_menu_action(s, 'pickup', {'slot' -> source});
            _ap_menu_action(s, 'pickup', {'slot' -> target});
            if(screen_property(s, 'cursor') != null, _ap_menu_action(s, 'pickup', {'slot' -> source}));
            after = inventory_get(s, target);
            _ap_require(after != null && after:1 == held + stack:1 && screen_property(s, 'cursor') == null,
                'Workstation item transfer failed.');
            moved += stack:1
        ,
            _ap_transfer_one(p, s, slot, target);
            moved += 1
        )
    );
    moved
);

_ap_transfer_one(p, s, inventory_slot, target) -> (
    source = _ap_slot(s, inventory_slot);
    before = inventory_get(s, target);
    _ap_menu_action(s, 'pickup', {'slot' -> source});
    _ap_menu_action(s, 'pickup', {'slot' -> target, 'button' -> 1});
    if(screen_property(s, 'cursor') != null, _ap_menu_action(s, 'pickup', {'slot' -> source}));
    after = inventory_get(s, target);
    _ap_require(after != null && after:1 == if(before == null, 1, before:1 + 1) &&
        screen_property(s, 'cursor') == null, 'Workstation item transfer failed.')
);

_ap_smelt_tick(p) -> (
    if(global_ap:'furnace_dimension' != current_dimension(),
        if(global_ap:'furnace_owned',
            _ap_blocked('Blocked: return to the owned furnace dimension before continuing.');
            return(true)
        );
        global_ap:'furnace' = null;
        global_ap:'furnace_dimension' = current_dimension()
    );
    if(global_ap:'furnace_owned' && !loaded(global_ap:'furnace'),
        if(_ap_return_surface(p), return(true));
        _ap_blocked('Blocked: return to the owned furnace before continuing.');
        return(true)
    );
    if(global_ap:'furnace' != null &&
        (!loaded(global_ap:'furnace') || str(block(global_ap:'furnace')) != 'furnace'),
        global_ap:'furnace' = null;
        global_ap:'furnace_owned' = false
    );
    choice = _ap_smelt_choice(p);
    s = global_ap:'furnace_screen';
    owned = global_ap:'furnace_owned';
    job = global_ap:'borrowed_smelt';
    if(job != null && (job:'dimension' != current_dimension() || !loaded(job:'pos') ||
        str(block(job:'pos')) != 'furnace' || (s == null && !_ap_contains(global_ap:'station_choices', job:'pos'))),
        _ap_trace(p, 'borrowed_furnace_unavailable', job);
        global_ap:'borrowed_smelt' = null;
        _ap_save(p);
        job = null
    );
    if(choice == null && !owned && job == null && s == null, return(false));
    furnace = if(owned, global_ap:'furnace', s != null, global_ap:'furnace_screen_pos',
        job != null, job:'pos', _ap_nearby_station('furnace'));
    if(furnace == null,
        if(_ap_count(p, 'furnace') == 0, return(false));
        _ap_close_crafting();
        target = _ap_station_spot(p);
        if(target == null, return(true));
        _ap_use_block(p, target + [0, -1, 0], target, 'furnace', 'furnace',
            _ap_find(p, _(stack) -> stack != null && stack:0 == 'furnace'));
        op = global_ap:'operation';
        if(op != null && op:'kind' == 'furnace',
            global_ap:'furnace' = target;
            global_ap:'furnace_owned' = true;
            _ap_save(p)
        );
        return(true)
    );
    _ap_close_crafting();
    if(s == null,
        if(_ap_count(p, 'leaf_litter') < 16 && _ap_wood_fuel_only(p) && _ap_gather_litter(p, 12), return(true));
        _ap_open_station(p, furnace, 'furnace', owned);
        return(true)
    );
    _ap_require(screen_property(s, 'valid') && screen_property(s, 'cursor') == null, 'Furnace menu is not usable.');
    slots = screen_property(s, 'slots');
    input = first(slots, !(_:'player_inventory') && _:'section' == 'input'):'index';
    fuel = first(slots, !(_:'player_inventory') && _:'section' == 'fuel'):'index';
    output = first(slots, !(_:'player_inventory') && _:'section' == 'result'):'index';
    _ap_require(input != null && fuel != null && output != null, 'Furnace slots are not available.');
    current = inventory_get(s, input);
    result = inventory_get(s, output);
    if(!owned,
        // Borrow an empty furnace; only collect the results of the input we deposited.
        made = _ap_smelt_result(if(job == null, '', job:'input'));
        conflict = if(job == null, current != null || result != null || inventory_get(s, fuel) != null,
            !((current == null || current:0 == job:'input') && (result == null || result:0 == made) &&
                if(current == null, 0, current:1) + if(result == null, 0, result:1) == job:'count'));
        if(conflict,
            _ap_close_furnace();
            _ap_skip_station(p, furnace, 'contents in use or changed');
            if(job != null, global_ap:'borrowed_smelt' = null; _ap_save(p));
            return(true)
        )
    );
    if(result != null,
        _ap_intent('Smelt: collecting ' + result:0, false);
        _ap_menu_action(s, 'quick_move', {'slot' -> output});
        _ap_require(inventory_get(s, output) == null, 'Free inventory space to collect the furnace output.');
        if(!owned,
            put(job, 'count', job:'count' - result:1);
            if(job:'count' <= 0, global_ap:'borrowed_smelt' = null);
            _ap_save(p)
        );
        if(result:0 == 'charcoal' && _ap_torch_batches(p) > 0, _ap_close_furnace());
        global_ap:'smelt_progress' = null;
        return(true)
    );
    _ap_require(current == null || _ap_smelt_result(current:0) != null, 'The furnace contains an unexpected input.');
    if(current == null && choice == null,
        if(!owned, _ap_close_furnace(); return(true));
        if(inventory_get(s, fuel) != null,
            _ap_menu_action(s, 'quick_move', {'slot' -> fuel});
            _ap_require(inventory_get(s, fuel) == null, 'Free inventory space to recover furnace fuel.')
        );
        _ap_close_furnace();
        _ap_recover_station(p, 'furnace');
        return(true)
    );
    if(current == null,
        recipes = recipe_data(choice:1, 'smelting');
        _ap_require(recipes != null && first(recipes, _ap_contains(_:1:0, choice:0)) != null,
            'No furnace recipe matches ' + choice:0 + '.');
        count = _ap_transfer(p, s, choice:0, input, _ap_smelt_batch(p, choice));
        if(!owned,
            global_ap:'borrowed_smelt' = {'pos' -> furnace, 'dimension' -> current_dimension(), 'input' -> choice:0,
                'count' -> count};
            _ap_save(p)
        );
        current = inventory_get(s, input);
        global_ap:'smelt_progress' = null
    );
    _ap_intent('Smelt: cooking ' + current:1 + ' ' + current:0, false);
    if(screen_property(s, 'fuel_progress') <= 0 && inventory_get(s, fuel) == null,
        fuel_choice = _ap_fuel_choice(p, current:1);
        // Fetch leaf litter lying nearby before burning wood; the furnace waits with its input.
        if(_ap_wood_fuel_only(p) && _ap_count(p, 'leaf_litter') < 16 && length(_ap_litter_cells(p, 12)) > 0,
            _ap_close_furnace();
            return(true)
        );
        if(fuel_choice == null,
            _ap_close_furnace();
            global_ap:'need_fuel' = true;
            global_ap:'smelt_progress' = null;
            return(true)
        );
        if(fuel_choice:1 == 0,
            // Planks made from one log smelt four times as much as the log itself.
            _ap_close_furnace();
            _ap_make_planks(p);
            return(true)
        );
        _ap_transfer(p, s, _ap_inventory(p):(fuel_choice:0):0, fuel, fuel_choice:1)
    );
    progress = screen_property(s, 'cook_progress');
    if(global_ap:'smelt_progress' == null || global_ap:'smelt_progress':0 != progress,
        global_ap:'smelt_progress' = [progress, tick_time()]
    );
    _ap_require(tick_time() - global_ap:'smelt_progress':1 < 400, 'Furnace cooking made no progress.');
    true
);

_ap_food_surface(b) -> type(b) == 'block' &&
    (block_tags(b, 'logs') || block_tags(b, 'leaves') || block_tags(b, 'planks') || _ap_soil(pos(b)) ||
        block_tags(b, 'base_stone_overworld') || has(global_ap_ores, str(b)) ||
        _ap_contains([... global_ap_building, 'stone', 'cobblestone', 'deepslate', 'netherrack', 'sand', 'gravel',
            'bedrock', 'obsidian', 'blackstone', 'end_stone'], str(b)));

_ap_plantable_food(item) -> _ap_contains(['carrot', 'potato', 'sweet_berries', 'glow_berries'], item);

_ap_food_slot(stacks, hunger) -> (
    choices = filter(range(length(stacks)), stacks:_ != null && has(global_ap_food, stacks:_:0));
    if(length(choices) == 0, return(null));
    sort_key(choices, [
        if(_ap_contains(global_ap_fallback_food, stacks:_:0), 1, 0),
        if(_ap_plantable_food(stacks:_:0), 1, 0),
        abs(global_ap_food:(stacks:_:0) - (20 - hunger))
    ]):0
);

_ap_food_tick(p) -> (
    hunger = p ~ 'hunger';
    if(hunger > 14 && (p ~ 'health' >= 18 || hunger >= 20), return(false));
    stacks = _ap_inventory(p);
    if(hunger > 6 && p ~ 'health' >= 12,
        stacks = map(stacks, if(_ != null && has(global_ap_smelts, _:0), null, _))
    );
    slot = _ap_food_slot(stacks, hunger);
    if(slot == null, return(false));
    _ap_abort(p);
    _ap_close_crafting();
    _ap_close_furnace();
    _ap_equip(p, slot);
    _ap_intent('Eat: ' + stacks:slot:0, false);
    plantable = _ap_plantable_food(stacks:slot:0);
    hit = query(p, 'trace');
    if(hit != null && (plantable || !_ap_food_surface(hit)),
        if(!_ap_set_angles(p, [global_ap:'expected':0, -85]), return(true));
        hit = query(p, 'trace')
    );
    _ap_require(hit == null || (!plantable && _ap_food_surface(hit)), 'No safe direction for eating without interacting.');
    global_ap:'look_target' = global_ap:'expected';
    if(!_ap_same_angles(global_ap:'expected', _ap_rotation(p ~ 'location')), return(true));
    global_ap:'operation' = {'kind' -> 'eat', 'hunger' -> hunger, 'since' -> time()};
    _ap_command(p, 'use continuous');
    true
);

_ap_threats(p) -> filter(entity_area('living', p, [12, 6, 12]),
    _ != p && query(_, 'health') > 0 &&
    (query(_, 'target') == p ||
        (_ == global_ap:'last_attacker' && time() - global_ap:'last_hurt' < 10000) ||
        (_ap_contains(['creeper', 'zombie', 'husk', 'drowned', 'skeleton', 'stray', 'bogged',
            'witch', 'pillager', 'vindicator', 'ravager', 'phantom', 'blaze',
            'wither_skeleton', 'zoglin', 'vex', 'breeze'], query(_, 'type')) &&
            _ap_distance(pos(_), pos(p)) < 49))
);

// Walks toward a stance within reach of a moving threat, keeping the chosen stance while it still qualifies.
_ap_close_in(p, threat) -> (
    target = pos(threat);
    goal = global_ap:'goal';
    if(goal == null || _ap_distance(_ap_center(goal), target) > 6.25 || !_ap_walkable(goal),
        choices = filter(keys(global_ap:'graph'), _ap_walkable(_) && _ap_distance(_ap_center(_), target) <= 6.25);
        if(length(choices) == 0, return(false));
        goal = sort_key(choices, _ap_distance(_ap_center(_), pos(p))):0
    );
    if(!_ap_navigate(p, goal), return(false));
    _ap_follow_path(p);
    true
);

// Steps away from the threats; cornered, it hits back, walls the passage off, digs out or waits facing them.
_ap_retreat(p, threat, threats) -> (
    _ap_intent('Defend: retreating from ' + query(threat, 'type'), false);
    here = _ap_cell(p);
    choices = filter(_ap_neighbors(here),
        candidate = _ap_center(_);
        _ap_distance(candidate, pos(threat)) > _ap_distance(pos(p), pos(threat)) &&
        all(threats, _ap_distance(pos(_), candidate) >= _ap_distance(pos(_), pos(p))));
    if(length(choices) == 0,
        // Cornered, e.g. at a tunnel's dead end: hit back, since knockback pushes a creeper away,
        // or wall off the passage the threat is coming through before digging a way out.
        _ap_halt(p);
        aim = query(p, 'aim_target', threat, 3);
        if(aim != null,
            _ap_intent('Defend: cornered, fighting ' + query(threat, 'type'), false);
            if(aim:'visible', _ap_strike(p, threat));
            _ap_combat_aim(p, threat, if(aim:'visible', aim:'point', null));
            return(true)
        );
        if(_ap_wall_off(p, threat) || _ap_try_escape(p), return(true));
        // Nothing to do yet: face the threat and strike as soon as it comes within reach.
        _ap_intent('Defend: cornered by ' + query(threat, 'type') + ', waiting for it to come within reach', false);
        _ap_combat_aim(p, threat, null);
        return(true)
    );
    escape = sort_key(choices, -_ap_distance(_ap_center(_), pos(threat))):0;
    _ap_walk_step(p, escape);
    true
);

// One mob at a time, like a player fighting it: the view snaps onto the mob and stays on it, a swing lands as soon
// as the weapon has recharged, and between swings autoplay keeps after the mob (straight at it over open ground,
// otherwise along a path) so the next swing is in reach the moment it is ready. The shield is held up toward the
// mob while the weapon recharges, which also stops a skeleton's arrows. A mob that cannot be reached is avoided.
_ap_fight(p, threat, threats) -> (
    type = query(threat, 'type');
    aim = query(p, 'aim_target', threat, 3);
    visible = aim != null && aim:'visible';
    struck = visible && _ap_strike(p, threat);
    shielded = !struck && tick_time() < global_ap:'attack_at' && _ap_shield_up(p);
    if(!_ap_chase(p, threat, if(aim != null, 2.2, 1.0)),
        if(aim != null,
            global_ap:'path' = [];
            global_ap:'goal' = null;
            _ap_halt(p)
        , !_ap_close_in(p, threat),
            _ap_shield_down(p);
            return(_ap_retreat(p, threat, threats))
        )
    );
    _ap_intent('Defend: ' + if(struck, 'striking ', aim != null, 'fighting ', 'closing in on ') + type +
        if(shielded, ' behind the shield', ''), false);
    _ap_combat_aim(p, threat, if(visible, aim:'point', null));
    true
);

// A single creeper is kept at a distance with knockback: hit it as soon as it is in reach and the weapon is
// recharged, and only close in when ready to strike. While recharging, a raised shield takes the blast from the
// front; without one, autoplay backs off if the creeper comes close.
_ap_fight_creeper(p, creeper, threats) -> (
    distance = sqrt(_ap_distance(pos(creeper), pos(p)));
    ready = tick_time() >= global_ap:'attack_at';
    aim = if(ready, query(p, 'aim_target', creeper, 3), null);
    if(aim != null && aim:'visible',
        _ap_intent('Defend: knocking the creeper back', false);
        global_ap:'path' = [];
        global_ap:'goal' = null;
        _ap_halt(p);
        _ap_strike(p, creeper);
        _ap_combat_aim(p, creeper, aim:'point');
        return(true)
    );
    if(ready && distance > 5 && (_ap_chase(p, creeper, 2.4) || _ap_close_in(p, creeper)),
        _ap_intent('Defend: closing in on the creeper', false);
        _ap_combat_aim(p, creeper, null);
        return(true)
    );
    shielded = _ap_shield_up(p);
    if(distance < 4.5 && !shielded, return(_ap_retreat(p, creeper, threats)));
    _ap_intent('Defend: keeping the creeper at a distance' + if(shielded, ' behind the shield', ''), false);
    global_ap:'path' = [];
    global_ap:'goal' = null;
    _ap_halt(p);
    _ap_combat_aim(p, creeper, null);
    true
);

// Blocks the tunnel cell between the player and a threat it cannot retreat from.
_ap_wall_off(p, threat) -> (
    here = _ap_cell(p);
    delta = pos(threat) - _ap_center(here);
    toward = if(abs(delta:0) >= abs(delta:2), [if(delta:0 < 0, -1, 1), 0, 0], [0, 0, if(delta:2 < 0, -1, 1)]);
    for([here + toward, here + toward + [0, 1, 0]],
        if(_ap_clear(_) && _ap_building_slot(p) != null && _ap_seal(p, _),
            _ap_intent('Defend: walling off ' + query(threat, 'type'), false);
            return(true)
        )
    );
    false
);

// A mob that cannot get to the player right now, such as a zombie stuck behind a wall, on a ledge or in a hole: neither
// its own path nor a walking route worked out here (see _ap_mob_can_reach) gets it to the player, for two seconds.
// It is left alone and work goes on until it finds a way, comes within 3.5 blocks or hits the player. Archers,
// fliers and wall climbers do not need a walking route, so they always count.
_ap_threat_stuck(p, threat) -> (
    watch = global_ap:'threat_watch';
    id = threat ~ 'id';
    if(_ap_contains(['skeleton', 'stray', 'bogged', 'pillager', 'witch', 'blaze', 'breeze', 'ghast', 'phantom', 'vex',
            'spider', 'cave_spider'], query(threat, 'type')) ||
        (threat == global_ap:'last_attacker' && time() - global_ap:'last_hurt' < 10000) ||
        _ap_distance(pos(threat), pos(p)) <= 12.25,
        delete(watch, id);
        return(false)
    );
    entry = watch:id;
    // The route is worked out once a second per mob; it is too costly for every tick.
    if(entry == null || tick_time() - entry:'checked' >= 20,
        path = query(threat, 'path');
        reach = (path != null && length(path) > 0 &&
            _ap_distance(pos(path:(length(path) - 1):0), pos(p)) <= 6.25) || _ap_mob_can_reach(p, threat);
        if(entry == null, entry = {'since' -> null, 'traced' -> false}; put(watch, id, entry));
        entry:'checked' = tick_time();
        if(reach, entry:'since' = null; entry:'traced' = false,
            entry:'since' == null, entry:'since' = tick_time())
    );
    stuck = entry:'since' != null && tick_time() - entry:'since' >= 40;
    if(stuck && !entry:'traced',
        entry:'traced' = true;
        _ap_trace(p, 'threat_ignored', {'type' -> query(threat, 'type'), 'pos' -> map(pos(threat), floor(_)),
            'reason' -> 'no walking route to the player'})
    );
    stuck
);

// Where a walking mob could stand: two cells of open space or water (it swims) over a solid floor, or in water.
_ap_mob_stand(cell) -> (
    up = [0, 1, 0];
    loaded(cell) && all([cell, cell + up], _ap_clear(_) || _ap_water(_)) &&
        (_ap_water(cell) || (solid(cell - up) && !liquid(cell - up)))
);

// Whether a walking mob could get from where it stands to within a block of the player, the way mob pathfinding
// moves: to a neighbouring cell on the same level, one block up (not onto a fence or wall, with headroom), or down a
// drop of at most three. A ledge higher than a block, a gap, a door or lava stops it. The search stays around the
// two of them, so a long way round counts as none; a search too big to finish counts as a way.
_ap_mob_can_reach(p, mob) -> (
    up = [0, 1, 0];
    goal = _ap_cell(p);
    start = map(pos(mob), floor(_));
    // A jumping or falling mob is settled onto the floor below it.
    k = 0;
    while(!_ap_mob_stand(start) && k < 3, 3, start = start - up; k += 1);
    if(!_ap_mob_stand(start), return(true));
    span = sqrt(_ap_horizontal_distance(start, goal)) + 8;
    queue = [start];
    seen = {start -> true};
    i = 0;
    while(i < length(queue), 800,
        c = queue:i;
        i += 1;
        if(abs(c:0 - goal:0) <= 1 && abs(c:2 - goal:2) <= 1 && abs(c:1 - goal:1) <= 1, return(true));
        for(global_ap_directions,
            side = c + _;
            next = if(_ap_mob_stand(side), side,
                _ap_mob_stand(side + up) && (_ap_clear(c + up * 2) || _ap_water(c + up * 2)) &&
                    !block_tags(side, 'fences') && !block_tags(side, 'walls') && !block_tags(side, 'fence_gates'),
                    side + up,
                _ap_clear(side) && _ap_clear(side + up),
                    if(_ap_mob_stand(side - up), side - up, _ap_mob_stand(side - up * 2), side - up * 2,
                        _ap_mob_stand(side - up * 3) && (_ap_clear(side - up) || _ap_water(side - up)), side - up * 3,
                        null),
                null);
            if(next != null && !has(seen, next) && abs(next:1 - goal:1) <= 8 &&
                _ap_horizontal_distance(next, goal) <= span ^ 2,
                put(seen, next, true);
                put(queue, null, next)
            )
        )
    );
    i >= 800
);

_ap_defend(p) -> (
    // Digging in place may be interrupted; mid-air pillars and footholds are finished first.
    if(global_ap:'terrain' != null && _ap_contains(['up', 'pillar', 'build'], global_ap:'terrain':'kind'),
        return(false));
    if(tick_time() % 4 == 0,
        global_ap:'threats' = _ap_threats(p);
        ids = map(global_ap:'threats', _ ~ 'id');
        watch = global_ap:'threat_watch';
        for(keys(watch), if(!_ap_contains(ids, _), delete(watch, _)))
    );
    threats = filter(global_ap:'threats', !query(_, 'removed') && query(_, 'health') > 0 && !_ap_threat_stuck(p, _));
    if(length(threats) == 0,
        if(global_ap:'defending',
            _ap_command(p, 'stop');
            global_ap:'blocking' = false;
            _ap_halt(p);
            global_ap:'path' = [];
            global_ap:'goal' = null
        );
        global_ap:'defending' = false;
        return(false)
    );
    if(!global_ap:'defending', _ap_abort(p));
    global_ap:'defending' = true;
    threat = sort_key(threats, _ap_distance(pos(_), pos(p))):0;
    creepers = filter(threats, query(_, 'type') == 'creeper');
    // Run only from more than one creeper, from players, or when badly hurt; everything else is fought.
    if(length(creepers) > 1 || first(threats, query(_, 'type') == 'player') != null || p ~ 'health' < 8,
        _ap_shield_down(p);
        return(_ap_retreat(p, threat, threats)));
    creeper = first(creepers, _ap_distance(pos(_), pos(p)) <= 36);
    if(creeper != null, return(_ap_fight_creeper(p, creeper, threats)));
    _ap_fight(p, threat, threats)
);

_ap_collect_items(p, items, label, focus) -> (
    items = filter(items, !has(global_ap:'ignored_items', _ ~ 'id'));
    if(length(items) == 0, global_ap:'loot' = null; return(false));
    item = if(_ap_contains(items, global_ap:'loot'), global_ap:'loot',
        sort_key(items, _ap_distance(pos(_), pos(p))):0);
    _ap_intent(label + ': picking up ' + query(item, 'item'):0, focus);
    global_ap:'loot' = item;
    // Other collectors reset 'loot' when they have nothing to pick up; that must not restart this drop's timer.
    if(!has(global_ap:'loot_started', item ~ 'id'), put(get(global_ap, 'loot_started'), item ~ 'id', time()));
    global_ap:'loot_since' = global_ap:'loot_started':(item ~ 'id');
    // Vanilla tests the item's box against the player's box inflated by (1, 0.5, 1).
    drop_pos = pos(item);
    reach = 1 + ((p ~ 'width') + (item ~ 'width')) / 2;
    low = drop_pos:1 - (p ~ 'height') - 0.5;
    high = drop_pos:1 + (item ~ 'height') + 0.5;
    choices = filter(keys(global_ap:'graph'),
        _:1 > low && _:1 < high && abs(_:0 + 0.5 - drop_pos:0) < reach &&
            abs(_:2 + 0.5 - drop_pos:2) < reach && _ap_walkable(_));
    carving = global_ap:'loot_carve' == item ~ 'id';
    if(time() - global_ap:'loot_since' > if(carving, 40000, 6000),
        put(get(global_ap, 'ignored_items'), item ~ 'id', true);
        return(false)
    );
    if(length(choices) == 0,
        // A drop in a hole too low to walk into, such as where ore was dug out of a wall: cut a two-high way to it
        // when it is worth it (ore, or anything while mining), the way a player digs out a dropped item.
        if(item ~ 'on_ground' && _ap_distance(drop_pos, pos(p)) <= 100 &&
            (_ap_mining_focus() || _ap_contains(global_ap_ore_drops, query(item, 'item'):0)),
            // Walk to the reachable spot closest to the drop first, then cut in from there.
            near = first(sort_key(filter(keys(global_ap:'graph'), _ap_walkable(_)),
                _ap_distance(_ap_center(_), drop_pos)), true);
            if(near != null && near != _ap_cell(p) &&
                _ap_distance(_ap_center(near), drop_pos) + 1 < _ap_distance(pos(p), drop_pos) && _ap_navigate(p, near),
                global_ap:'loot_carve' = item ~ 'id';
                return(true)
            );
            if(_ap_carve_toward(p, drop_pos),
                if(!carving, _ap_trace(p, 'drop_dig', {'item' -> query(item, 'item'):0, 'at' -> drop_pos}));
                global_ap:'loot_carve' = item ~ 'id';
                return(true)
            )
        );
        if(item ~ 'on_ground', put(get(global_ap, 'ignored_items'), item ~ 'id', true));
        return(!item ~ 'on_ground')
    );
    for(sort_key(choices, _ap_distance(_ap_center(_), pos(p))),
        if(_ap_navigate(p, _), return(true)));
    put(get(global_ap, 'ignored_items'), item ~ 'id', true);
    false
);

_ap_loot(p, tree) -> _ap_collect_items(p,
    filter(entity_area('item', tree:'root' + [0.5, 2, 0.5], [7, 5, 7]),
        _ap_contains([tree:'log', tree:'sapling', 'apple', 'stick', 'crafting_table'], query(_, 'item'):0)),
    global_ap:'wood_reason', global_ap:'working_focus'
);

_ap_metal_needed(p, material) -> (
    rank = global_ap_tools:material:0;
    (material == 'iron' && !_ap_has_shield(p)) ||
    first(global_ap_equipment, _ap_tool_rank(p, _) < rank) != null ||
        first(keys(global_ap_armor), _ap_equipped_armor_score(p, _) < rank) != null
);

// Surveys also record ores inside solid rock; only an ore with an open face can be seen and mined.
_ap_exposed(cell) -> first([... global_ap_directions, [0, 1, 0], [0, -1, 0]],
    side = cell + _;
    loaded(side) && !solid(side)) != null;

_ap_known_metal(p) -> first(['iron', 'copper'],
    material = _;
    _ap_metal_needed(p, material) && first(global_ap:'ores',
        loaded(_) && (name = str(block(_));
            has(global_ap_ores, name) && global_ap_ores:name:0 == material)) != null
);

_ap_known_coal(p) -> _ap_pick_rank(p) >= 1 && first(global_ap:'ores', loaded(_) &&
    !has(global_ap:'mining_rejected', _) && global_ap_ores:(str(block(_))):0 == 'coal' && _ap_exposed(_) &&
    _ap_safe_dig(p, _, false)) != null;

_ap_resource_count(p, resource) -> reduce(_ap_inventory(p), _a +
    if(_ != null && if(resource == 'stone', item_tags(_:0, 'stone_tool_materials'),
        resource == 'coal', _ap_contains(['coal', 'charcoal'], _:0),
        _ap_contains(['raw_' + resource, resource + '_ingot'], _:0)), _:1, 0), 0);

_ap_mine_resource(p, resource) -> (
    if(_ap_pick_rank(p) < if(_ap_contains(['iron', 'copper'], resource), 2, 1),
        global_ap:'mining_resource' = null;
        global_ap:'mining_target' = null;
        return(false)
    );
    if(length(filter(_ap_inventory(p), _ == null)) == 0,
        global_ap:'mining_resource' = null;
        global_ap:'mining_target' = null;
        _ap_blocked('Blocked: inventory full; free space before mining');
        return(false)
    );
    if(global_ap:'mining_resource' == null || global_ap:'mining_resource':0 != resource,
        global_ap:'mining_resource' = [resource, _ap_resource_count(p, resource)];
        global_ap:'mining_target' = null;
        _ap_trace(p, 'mining_resource_selected', resource)
    );
    if(_ap_resource_count(p, resource) > global_ap:'mining_resource':1,
        _ap_trace(p, 'mining_resource_collected', resource);
        global_ap:'mining_resource' = null;
        global_ap:'mining_target' = null;
        return(false)
    );
    _ap_intent('Gather materials: mining ' + resource, false);
    if(global_ap:'mining_target' != null && _ap_continue_mining(p), return(true));
    if(_ap_collect_materials(p), return(true));
    targets = [];
    if(resource == 'stone',
        graph = global_ap:'graph';
        excavated = global_ap:'excavated';
        origin = pos(p);
        nodes = sort_key(keys(graph), _ap_distance(_ap_center(_), origin));
        landings = filter(nodes, has(excavated, _) && _ap_walkable(_));
        faces = [... global_ap_directions, ... map(global_ap_directions, _ + [0, 1, 0]), [0, -1, 0], [0, 2, 0]];
        faces_to_check = {};
        for([... filter(slice(nodes, 0, min(32, length(nodes))), !has(excavated, _)), ... landings],
            here = _;
            landing = has(excavated, here);
            for(faces,
                cell = here + _;
                put(faces_to_check, cell, true);
                // A mined-out wall block exposes two more faces without becoming a standing position.
                if(landing && (_:0 != 0 || _:2 != 0) && _ap_clear(cell),
                    sideways = [_:2, 0, _:0];
                    put(faces_to_check, cell + sideways, true);
                    put(faces_to_check, cell - sideways, true)
                )
            )
        );
        targets = filter(keys(faces_to_check), loaded(_) && !has(excavated, _ + [0, 1, 0]) &&
            _ap_contains(global_ap_stone, str(block(_))))
    ,
        targets = filter(global_ap:'ores', loaded(_) && (name = str(block(_));
            has(global_ap_ores, name) && global_ap_ores:name:0 == resource) && _ap_exposed(_))
    );
    for(sort_key(targets, _ap_distance(_, pos(p))),
        if(!has(global_ap:'mining_rejected', _) && _ap_safe_dig(p, _, false),
            global_ap:'mining_target' = {'pos' -> _, 'block' -> str(block(_)), 'resource' -> resource};
            _ap_trace(p, 'mining_target_selected', null);
            if(_ap_continue_mining(p), return(true))
        )
    );
    if(resource == 'stone',
        // Extend the mine from its deepest reachable landing, not from a temporary mining or crafting stance.
        here = _ap_cell(p);
        for(sort_key(landings, [_:1, _ap_distance(_ap_center(_), origin)]),
            if(_ == here, break());
            if(_ap_travel(p, _, 'Navigate: following the existing mining staircase'), return(true))
        )
    );
    // Coal is renewable via charcoal. Do not start a blind staircase when surveyed coal is exhausted.
    if(resource == 'coal' || !_ap_dig_down(p),
        global_ap:'mining_resource' = null;
        return(false)
    );
    true
);

_ap_continue_mining(p) -> (
    job = global_ap:'mining_target';
    target = job:'pos';
    // A target hidden from several stances is not worth touring every remaining stance for.
    views = length(filter(keys(global_ap:'blocked'), _:0 == target + [0.5, 0.5, 0.5]));
    sight = if(has(global_ap:'sight_failures', target), global_ap:'sight_failures':target, 0);
    // Validate the target even if a detour temporarily put the player above it.
    // _ap_break will move to a different stance before starting an ordinary mining action.
    valid = loaded(target) && str(block(target)) == job:'block' && _ap_safe_dig(p, target, true) && views < 4 &&
        sight < 8;
    if(valid,
        if(_ap_break(p, target, if(job:'purpose' != null, job:'purpose', 'mine')) || length(global_ap:'path') > 0,
            return(true));
        if(_ap_mining_stance(p, target, target) != null, return(true))
    );
    _ap_trace(p, 'mining_target_rejected', if(valid, 'no usable mining stance',
        views >= 4 || sight >= 8, 'no clear view from ' + max(views, sight) + ' stances', 'target changed or unsafe'));
    put(get(global_ap, 'mining_rejected'), target, true);
    failures = global_ap:'ore_failures';
    if(length(failures) < 512, put(failures, target, if(has(failures, target), failures:target, 0) + 1));
    global_ap:'mining_target' = null;
    false
);

_ap_material_item(stack) -> stack != null &&
    (_ap_contains(['stick', 'torch', 'crafting_table', 'furnace', 'coal', 'charcoal', 'raw_iron', 'raw_copper',
        'iron_ingot', 'copper_ingot', 'leaf_litter', ... global_ap_building], stack:0) || item_tags(stack:0, 'planks') ||
        first(global_ap_species, stack:0 == _ + '_log') != null ||
        first([... global_ap_equipment, 'hoe'], _ap_tool_score(stack, _) >= 0) != null || _ap_reserved_pick(stack) ||
        _ap_shield_ok(stack) ||
        first(keys(global_ap_armor), _ap_armor_score(stack, _) >= 0) != null);

_ap_collect_materials(p) -> _ap_collect_items(p,
    filter(entity_area('item', p, [12, 5, 12]), _ap_material_item(query(_, 'item'))),
    if(global_ap:'focus' == 'wood', 'Collect wood', 'Create tools'), global_ap:'focus' == 'wood'
);

_ap_stash_tree(p) -> (
    if(global_ap:'tree' == null, return());
    _ap_require(length(global_ap:'pending_trees') < 16,
        'Too many unfinished trees; finish replanting before harvesting more.');
    put(get(global_ap, 'pending_trees'), null, global_ap:'tree');
    global_ap:'tree' = null;
    global_ap:'leaf_since' = 0;
    _ap_save(p)
);

// A set-aside tree is only worth returning to when logs remain, it is unloaded, or the carried
// saplings cover every unplanted root (all-planted trees just need closing).
_ap_tree_workable(p, tree) -> (
    if(!loaded(tree:'root'), return(true));
    if(first(tree:'logs', str(block(_)) == tree:'log') != null, return(true));
    if(_ap_scaffolded(tree), return(true));
    unplanted = filter(tree:'roots', !_ap_contains(tree:'planted', _) && str(block(_)) != tree:'sapling');
    length(unplanted) == 0 || _ap_count(p, tree:'sapling') >= length(unplanted)
);

_ap_pending_tree(p) -> (
    pending = global_ap:'pending_trees';
    index = first(range(length(pending)),
        pending:_:'dimension' == current_dimension() &&
        _ap_horizontal_distance(pending:_:'root', global_ap:'home') <= global_ap_search_radius ^ 2 &&
        _ap_tree_workable(p, pending:_));
    if(index == null, return(false));
    global_ap:'tree' = pending:index;
    delete(pending, index);
    global_ap:'leaf_since' = 0;
    _ap_save(p);
    _ap_survey_start(p);
    true
);

_ap_blocked(message) -> (
    if(global_ap:'wait_message' != message, logger('warn', '[autoplay] ' + message));
    global_ap:'reason' = 'blocked';
    global_ap:'wait_message' = message;
    global_ap:'retry_at' = time() + 5000;
    _ap_intent(message, false)
);

_ap_travel(p, goal, message) -> (
    if(!_ap_navigate(p, goal) || length(global_ap:'path') == 0, return(false));
    global_ap:'travel' = goal;
    global_ap:'wait_message' = message;
    _ap_intent(message, false);
    true
);

// Carving may dig beside sand or gravel; what falls simply refills the passage ahead and is dug again. It must not
// open a column that would drop onto the player's own cells, and never digs next to fluids or hazards.
_ap_carve_base(p) -> if(global_ap:'terrain' != null && global_ap:'terrain':'kind' == 'carve',
    global_ap:'terrain':'base', _ap_cell(p));

_ap_carve_safe(p, cell, here) -> (
    if(_ap_clear(cell), return(true));
    if(!_ap_excavatable(cell) || _ap_protected_support(cell) || _ap_ore_kept(p, cell), return(false));
    if(first([... global_ap_directions, [0, 1, 0], [0, -1, 0]],
        side = cell + _; !loaded(side) || liquid(side) || _ap_contains(global_ap_hazards, str(block(side)))) != null,
        return(false));
    above = cell + [0, 1, 0];
    if(cell:0 == here:0 && cell:2 == here:2 && _ap_falling_block(above), return(false));
    // Sand or gravel that falls away must not let water above it pour into the passage.
    top = above;
    while(loaded(top) && _ap_falling_block(top), 8, top = top + [0, 1, 0]);
    !loaded(top) || !liquid(top)
);

// Digs a two-high passage one step toward a target that walking cannot reach, rising or descending a block
// per step to follow its height, the way a player cuts through a hill. Every step needs a solid floor.
// A target almost straight above or below is reached by a staircase in whichever direction is open.
_ap_carve_toward(p, destination) -> (
    if(!p ~ 'on_ground', return(false));
    here = _ap_cell(p);
    up = [0, 1, 0];
    delta = destination - _ap_center(here);
    vertical = delta:0 ^ 2 + delta:2 ^ 2 < 2.25;
    if(vertical && abs(delta:1) < 2, return(false));
    dirs = if(vertical, sort_key(global_ap_directions, -(_:0 * delta:0 + _:2 * delta:2)),
        sort_key(filter(global_ap_directions, _:0 * delta:0 + _:2 * delta:2 > 0), -(_:0 * delta:0 + _:2 * delta:2)));
    rise = if(vertical, if(delta:1 > 0, ['up'], ['down']),
        delta:1 > 3, ['up', 'level'], delta:1 < -3, ['down', 'level'],
        delta:1 > 1, ['up', 'level', 'down'], delta:1 < -1, ['down', 'level', 'up'], ['level', 'up', 'down']);
    blocked = global_ap:'carve_blocked';
    refused = {};
    for(dirs,
        d = _;
        for(rise,
            option = _;
            if(option == 'level',
                next = here + d;
                cells = [next + up, next]
            , option == 'up',
                next = here + d + up;
                cells = [here + up * 2, next + up, next]
            ,
                // Down one block, or a short drop of up to three onto the first solid floor below.
                depth = first(range(1, 4), _ap_safe_floor(here + d - [0, _ + 1, 0]) ||
                    !(_ap_clear(here + d - [0, _ + 1, 0]) || _ap_carve_safe(p, here + d - [0, _ + 1, 0], here)));
                depth = if(depth == null || !_ap_safe_floor(here + d - [0, depth + 1, 0]), 1, depth);
                // While mining, the way has to stay walkable back up: one block per step, and a deeper drop only
                // into an opening that is already there, such as a cave, never one it would dig itself.
                if(depth > 1 && _ap_mining_focus() &&
                    first(range(2, depth + 1), !_ap_clear(here + d - [0, _, 0])) != null, depth = 1);
                next = here + d - [0, depth, 0];
                cells = [here + d + up, here + d, ... map(range(1, depth + 1), here + d - [0, _, 0])]
            );
            floor = next - up;
            why = if(has(blocked, [here, next]), 'tried',
                !_ap_safe_floor(floor) || _ap_contains(global_ap:'mining_route', floor), 'floor ' + str(block(floor)),
                (bad = first(cells, !_ap_carve_safe(p, _, here))) != null, 'unsafe ' + str(block(bad)) + ' at ' + str(bad),
                null);
            if(why != null, put(refused, str(d) + ' ' + option, why); continue());
            // A drop of more than one block is not a walking step: clear the column, then use a checked descent.
            if(option == 'down' && next:1 < here:1 - 1,
                uncleared = filter(cells, !_ap_clear(_));
                if(length(uncleared) > 0,
                    if(_ap_begin_terrain(p, uncleared, null, 'carve'),
                        _ap_trace(p, 'carve_step', {'from' -> here, 'clearing_drop_to' -> next, 'toward' -> destination});
                        return(true)
                    )
                ,
                    plan = _ap_descent_plan(p, here, next, false);
                    if(plan != null,
                        put(blocked, [here, next], true);
                        plan:'purpose' = 'return';
                        // While mining, the gap is filled back up to a one-block step after landing, as a player
                        // would place a block, so the staircase can be walked back up.
                        if(_ap_mining_focus(), plan:'restep' = here:1 - next:1 - 1);
                        _ap_abort(p);
                        global_ap:'recovering' = false;
                        global_ap:'terrain' = plan;
                        _ap_trace(p, 'carve_step', {'from' -> here, 'drop_to' -> next, 'toward' -> destination});
                        return(true)
                    )
                );
                put(refused, str(d) + ' ' + option, 'drop not possible');
                continue()
            );
            if(_ap_begin_terrain(p, filter(cells, !_ap_clear(_)), next, 'carve'),
                put(blocked, [here, next], true);
                _ap_trace(p, 'carve_step', {'from' -> here, 'to' -> next, 'toward' -> destination});
                return(true)
            );
            put(refused, str(d) + ' ' + option, 'terrain job refused')
        )
    );
    _ap_trace(p, 'carve_unavailable', {'at' -> here, 'toward' -> destination, 'refused' -> refused});
    false
);

_ap_head_for(p, destination, intent, label) -> (
    // Walking around without getting a block closer for 20 seconds means there is no obvious path.
    distance = sqrt(_ap_distance(pos(p), destination));
    track = global_ap:'heading';
    if(track == null || _ap_distance(track:'destination', destination) > 16 || distance < track:'best' - 1,
        track = {'destination' -> destination, 'best' -> distance, 'since' -> time()};
        global_ap:'heading' = track
    );
    stalled = time() - track:'since' > 20000;
    choices = filter(keys(global_ap:'graph'),
        _ap_walkable(_) && _ap_distance(_ap_center(_), destination) + 1 < _ap_distance(pos(p), destination));
    if(!stalled && length(choices) > 0,
        goal = sort_key(choices, _ap_distance(_ap_center(_), destination)):0;
        if(_ap_travel(p, goal, intent), return(true))
    );
    // Carve from the reachable spot closest to the target, not from wherever the search left off.
    if(stalled && length(choices) > 0 && track:'staged' == null,
        goal = sort_key(choices, _ap_distance(_ap_center(_), destination)):0;
        track:'staged' = goal;
        if(_ap_travel(p, goal, intent + ' (cutting a way through)'), return(true))
    );
    _ap_intent('Navigate: cutting a way toward ' + label, false);
    if(_ap_carve_toward(p, destination), return(true));
    // Ledge drops and footholds get a few tries per stall; after that the target counts as blocked.
    track:'expanded' = if(track:'expanded' == null, 1, track:'expanded' + 1);
    if(track:'expanded' <= 3 && _ap_expand_route(p, destination), return(true));
    _ap_blocked('Blocked: no safe route toward ' + label);
    false
);

_ap_towards(p, destination, message) -> _ap_head_for(p, destination, 'Navigate: returning to ' + message, message);

_ap_explore(p, resource) -> (
    if(global_ap:'tree' != null, _ap_stash_tree(p));
    here = pos(p);
    choices = filter(keys(global_ap:'graph'),
        _ap_distance(_ap_center(_), here) >= 25 &&
        _ap_horizontal_distance(_, global_ap:'home') <= global_ap_search_radius ^ 2 &&
        _ap_walkable(_));
    ranked = sort_key(choices,
        candidate = _;
        -min(map(global_ap:'searched', _ap_distance(candidate, _))));
    for(slice(ranked, 0, min(8, length(ranked))),
        goal = _;
        if(min(map(global_ap:'searched', _ap_distance(goal, _))) >= 25 &&
            _ap_travel(p, goal, 'Search: finding ' + resource), return())
    );
    if(_ap_try_escape(p), return());
    if(length(_ap_neighbors(_ap_cell(p))) > 0 && _ap_expand_route(p, null), return());
    _ap_blocked('Blocked: no safe unexplored route to ' + resource + ' within ' + global_ap_search_radius + ' blocks')
);

_ap_food_block(cell) -> (
    if(!loaded(cell), return(null));
    name = str(block(cell));
    if(name == 'melon', return('melon'));
    if(name == 'sweet_berry_bush' && number(block_state(cell, 'age')) >= 2, return('berries'));
    if(_ap_contains(['cave_vines', 'cave_vines_plant'], name) &&
        block_state(cell, 'berries') == 'true', return('berries'));
    if(_ap_contains(global_ap_mushrooms, name), return('mushroom'));
    // Only ripe crops: unripe wheat and beetroots would drop nothing but seeds.
    if(has(global_ap_crops, name) && number(block_state(cell, 'age')) >= global_ap_crops:name:1, return('crop'));
    null
);

_ap_forage(p, cell) -> (
    kind = _ap_food_block(cell);
    if(kind == null, return(false));
    if(kind != 'berries', return(_ap_break(p, cell, 'food')));
    point = cell + [0.5, 0.5, 0.5];
    if(!_ap_approach(p, point, 4.2, null), return(length(global_ap:'path') > 0));
    _ap_intent('Gather food: picking ripe berries', false);
    if(!_ap_aim(p, point), return(true));
    if(!_ap_trace_block(p, cell),
        put(get(global_ap, 'blocked'), [point, _ap_cell(p)], true);
        return(false)
    );
    _ap_equip(p, _ap_find(p, _(stack) -> stack == null));
    global_ap:'operation' = {'kind' -> 'forage', 'target' -> cell, 'since' -> time()};
    _ap_command(p, 'use once');
    true
);

_ap_is_fish(entity) -> entity != null && _ap_contains(global_ap_fish, query(entity, 'type'));

_ap_prey(entity) -> (
    if(entity == null || query(entity, 'removed') || query(entity, 'health') <= 0 ||
        query(entity, 'custom_name') != null, return(false));
    // Bucketed fish are usually someone's aquarium; wild fish must still be in water.
    if(_ap_is_fish(entity),
        return(!bool(parse_nbt(query(entity, 'nbt')):'FromBucket') && liquid(pos(entity))));
    if(!_ap_contains(['cow', 'mooshroom', 'pig', 'sheep', 'rabbit', 'chicken'], query(entity, 'type')) ||
        query(entity, 'breeding_age') < 0 || query(entity, 'is_riding') || query(entity, 'is_ridden'),
        return(false)
    );
    data = parse_nbt(query(entity, 'nbt'));
    !has(data, 'Leash') && !has(data, 'leash') && !has(data, 'Owner') && !has(data, 'owner') &&
        !bool(data:'Tame') && !bool(data:'tame')
);

_ap_hunt(p, prey) -> (
    // Whether it is still prey (adult, unowned, food still wanted) is checked every few ticks; the chase runs every
    // tick.
    if(query(prey, 'removed') || query(prey, 'health') <= 0 ||
        ((global_ap:'hunt' != prey || tick_time() % 4 == 0) && (!_ap_prey(prey) || !_ap_food_short(p) ||
            _ap_horizontal_distance(pos(prey), global_ap:'home') > _ap_search_limit() ^ 2)),
        if(global_ap:'hunt' != null, _ap_abort(p));
        return(false)
    );
    if(_ap_is_fish(prey), return(_ap_hunt_fish(p, prey)));
    if(global_ap:'hunt' != prey,
        global_ap:'hunt' = prey;
        global_ap:'hunt_since' = time();
        global_ap:'hunt_health' = query(prey, 'health')
    );
    if(query(prey, 'health') < global_ap:'hunt_health',
        global_ap:'hunt_since' = time();
        global_ap:'hunt_health' = query(prey, 'health')
    );
    if(time() - global_ap:'hunt_since' > 15000,
        put(get(global_ap, 'ignored_food'), prey ~ 'id', true);
        _ap_abort(p);
        return(false)
    );
    _ap_intent('Gather food: hunting ' + query(prey, 'type'), false);
    aim = query(p, 'aim_target', prey, 3);
    visible = aim != null && aim:'visible';
    if(visible, _ap_strike(p, prey));
    // Between swings it keeps after the fleeing animal, so the next swing lands as soon as the weapon has recharged.
    if(!_ap_chase(p, prey, if(visible, 1.5, 0.8)),
        if(visible,
            global_ap:'path' = [];
            global_ap:'goal' = null;
            _ap_halt(p)
        ,
            goal = global_ap:'goal';
            if(goal == null || length(global_ap:'path') == 0 || _ap_distance(_ap_center(goal), pos(prey)) > 4,
                choices = filter(keys(global_ap:'graph'),
                    _ap_walkable(_) && _ap_horizontal_distance(_, global_ap:'home') <= _ap_search_limit() ^ 2 &&
                    _ap_distance(_ap_center(_), pos(prey)) <= 4);
                if(length(choices) == 0,
                    _ap_abort(p);
                    return(false)
                );
                goal = sort_key(choices, _ap_distance(_ap_center(_), pos(prey))):0;
                if(!_ap_navigate(p, goal),
                    put(get(global_ap, 'ignored_food'), prey ~ 'id', true);
                    _ap_abort(p);
                    return(false)
                )
            )
        )
    );
    _ap_combat_aim(p, prey, if(visible, aim:'point', null));
    true
);

_ap_provision_food(p, search) -> (
    _ap_close_crafting();
    _ap_intent('Gather food: ' + if(_ap_mining_focus(),
        _ap_meal_count(p) + '/' + global_ap_mine_meals + ' meals for mining',
        _ap_food_points(p) + '/' + global_ap_food_reserve + ' nourishment stored'), false);
    if(_ap_collect_items(p,
        filter(entity_area('item', p, [12, 5, 12]), _ap_food_item(query(_, 'item'):0)),
        'Gather food', false), return(true));
    plants = filter(global_ap:'forages', !has(global_ap:'ignored_food', _) && _ap_food_block(_) != null);
    for(sort_key(plants, _ap_distance(_, pos(p))),
        if(_ap_forage(p, _) || length(global_ap:'path') > 0, return(true))
    );
    // Before tools are ready, take nearby food without getting trapped in a search or unarmed hunt.
    if(!search, return(false));
    prey = filter(entity_area('creature', p, [12, 5, 12]),
        !has(global_ap:'ignored_food', _ ~ 'id') && _ap_prey(_) &&
        _ap_horizontal_distance(pos(_), global_ap:'home') <= _ap_search_limit() ^ 2);
    for(sort_key(prey, _ap_distance(pos(_), pos(p))),
        if(_ap_hunt(p, _), return(true))
    );
    // A focus only takes food from the surveyed area; fishing waits and searches would pull it away.
    if(search == 'local', return(false));
    if(_ap_go_fishing(p), return(true));
    if(_ap_plant_new(p), return(true));
    trip = global_ap:'trip';
    if(trip != null,
        if(_ap_trip_go(p), return(true));
        // Arrived, but fishing is not possible or no longer productive here.
        _ap_exhaust_area(trip:'target');
        return(_ap_trip_return(p))
    );
    if(_ap_distance(pos(p), global_ap:'anchor') > 16,
        _ap_survey_start(p);
        return(true)
    );
    if(_ap_return_surface(p), return(true));
    // Long trips to distant water would leave a wood collection area unattended.
    if(global_ap:'focus' != 'wood',
        if(_ap_scan_wanted(p), _ap_scan_start(p); return(true));
        water = _ap_water_target(p);
        if(water != null && _ap_trip_allowed(p), _ap_start_trip(p, water); return(true))
    );
    _ap_explore(p, 'food');
    true
);

// Farming: remembered farmland is replanted with the crop it last carried, or any carried seed.
_ap_note_farmland(cell, crop) -> (
    farmland = global_ap:'navigation':'farmland';
    entry = farmland:cell;
    if(entry == null, put(farmland, cell, [if(crop == null, '', crop), false]),
        crop != null && entry:0 != crop, put(farmland, cell, [crop, entry:1]))
);

_ap_skip_farm(cell) -> put(get(global_ap, 'farm_skip'), cell, time() + 300000);
_ap_farm_skipped(cell) -> has(global_ap:'farm_skip', cell) && global_ap:'farm_skip':cell > time();
_ap_owned_farmland() -> length(filter(values(global_ap:'navigation':'farmland'), _:1));

// Complete partially surveyed fields and prune farmland that was removed or is out of range.
_ap_survey_farmland() -> (
    farmland = global_ap:'navigation':'farmland';
    anchor = global_ap:'anchor';
    for(keys(farmland),
        if(_ap_horizontal_distance(_, global_ap:'home') > (_ap_search_limit() + 12) ^ 2 ||
            (loaded(_) && str(block(_)) != 'farmland'), delete(farmland, _))
    );
    queue = filter(keys(farmland), loaded(_) && _ap_horizontal_distance(_, anchor) <= 400);
    visited = {};
    for(queue, put(visited, _, true));
    index = 0;
    while(index < length(queue), 192,
        cell = queue:index;
        index += 1;
        crop = cell + [0, 1, 0];
        if(_ap_food_block(crop) != null && !_ap_contains(global_ap:'forages', crop),
            put(get(global_ap, 'forages'), null, crop));
        for(global_ap_directions,
            next = cell + _;
            if(!has(visited, next) && length(queue) < 192 && loaded(next) && str(block(next)) == 'farmland',
                put(visited, next, true);
                above = str(block(next + [0, 1, 0]));
                _ap_note_farmland(next, if(has(global_ap_crops, above), above, null));
                put(queue, null, next)
            )
        )
    );
    farmland != global_ap:'survey':'old_farmland'
);

_ap_sow_crop(p, remembered) -> (
    if(remembered != '' && _ap_count(p, global_ap_crops:remembered:0) > 0, return(remembered));
    seed = first(global_ap_seed_order, _ap_count(p, _) > 0);
    if(seed == null, null, first(keys(global_ap_crops), global_ap_crops:_:0 == seed))
);

_ap_sow(p) -> (
    farmland = global_ap:'navigation':'farmland';
    if(length(farmland) == 0, return(false));
    here = _ap_cell(p);
    empty = filter(keys(farmland), _ap_horizontal_distance(_, here) <= 576 && !_ap_farm_skipped(_) &&
        loaded(_) && str(block(_)) == 'farmland' && air(_ + [0, 1, 0]));
    if(length(empty) == 0, return(false));
    seeds = map(values(global_ap_crops), _:0);
    if(_ap_collect_items(p, filter(entity_area('item', p, [8, 4, 8]), _ap_contains(seeds, query(_, 'item'):0)),
        'Farm', false), return(true));
    for(sort_key(empty, _ap_distance(_, pos(p))),
        soil = _;
        crop = _ap_sow_crop(p, farmland:soil:0);
        if(crop == null, return(false));
        seed = global_ap_crops:crop:0;
        slot = _ap_find(p, _(stack, outer(seed)) -> stack != null && stack:0 == seed);
        if(_ap_use_block(p, soil, soil + [0, 1, 0], crop, 'sow', slot) || length(global_ap:'path') > 0 ||
            _ap_farm_retry(p, soil, null), return(true));
        _ap_skip_farm(soil)
    );
    false
);

// Neighbouring crops can hide a top face from one stance; try the remaining stances before giving up.
_ap_farm_retry(p, soil, exclude) ->
    _ap_stance(p, soil + [0.5, _ap_top_face(soil) - 0.01, 0.5], 4.2, exclude) != null;

// Seeds worth spending on a new plot; edible seeds keep at least one for eating.
_ap_new_seed(p) -> first(global_ap_seed_order, _ap_count(p, _) >= if(has(global_ap_food, _), 2, 1));

_ap_bank_water(cell) -> loaded(cell) && _ap_clear(cell) && str(block(cell + [0, -1, 0])) == 'water';

// Fishing banks may be steep: open air down to a water surface up to six blocks below the bank. Falling into
// water causes no damage, and swimming only starts when a low bank to climb out on exists nearby.
_ap_fishing_water(cell) -> loaded(cell) && _ap_clear(cell) &&
    (depth = first(range(1, 7), !_ap_clear(cell - [0, _, 0])); depth != null &&
        str(block(cell - [0, depth, 0])) == 'water');

// The open water surface next to a bank, or null.
_ap_bank_surface(bank) -> (
    side = first(global_ap_directions, _ap_fishing_water(bank + _));
    if(side == null, return(null));
    column = bank + side;
    depth = first(range(1, 7), !_ap_clear(column - [0, _, 0]));
    column - [0, depth - 1, 0]
);

_ap_tillable(p, soil) -> (
    cell = soil + [0, 1, 0];
    loaded(soil) && _ap_contains(['grass_block', 'dirt'], str(block(soil))) &&
        (air(cell) || _ap_contains(['short_grass', 'fern'], str(block(cell)))) &&
        cell != _ap_cell(p) && _ap_walkable(cell) && see_sky(cell) && !_ap_farm_skipped(soil) &&
        !_ap_protected_support(soil) && !_ap_contains(global_ap:'mining_route', cell) &&
        !_ap_contains(global_ap:'tree':'roots', cell) && !has(global_ap:'navigation':'workstations', cell) &&
        first(global_ap:'pending_trees', _ap_contains(_:'roots', cell)) == null
);

// Soil within two blocks of a bank is within farmland's four-block hydration range. Banks stay walkable.
_ap_till_sites(p) -> (
    if(global_ap:'till_sites' != null, return(global_ap:'till_sites'));
    shores = global_ap:'shores';
    graph = global_ap:'graph';
    farmland = global_ap:'navigation':'farmland';
    here = _ap_cell(p);
    cells = {};
    for(slice(sort_key(keys(shores), _ap_distance(_, here)), 0, min(24, length(shores))),
        shore = _;
        for(range(-2, 3),
            dx = _;
            for(range(-2, 3),
                cell = shore + [dx, 0, _];
                if(has(graph, cell) && !has(shores, cell), put(cells, cell, true))
            )
        )
    );
    soils = filter(map(keys(cells), _ + [0, -1, 0]), _ap_tillable(p, _));
    soils = sort_key(soils,
        soil = _;
        [if(first(global_ap_directions, has(farmland, soil + _)) != null, 0, 1), _ap_distance(soil, here)]);
    global_ap:'till_sites' = slice(soils, 0, min(16, length(soils)));
    global_ap:'till_sites'
);

// A new plot is an investment: only once nothing ripe is left to pick nearby.
_ap_till_wanted(p) -> _ap_food_short(p) &&
    _ap_owned_farmland() < global_ap_farm_limit && _ap_new_seed(p) != null &&
    _ap_horizontal_distance(_ap_cell(p), global_ap:'home') <= global_ap_search_radius ^ 2 &&
    first(global_ap:'forages', !has(global_ap:'ignored_food', _) && _ap_food_block(_) != null) == null &&
    length(_ap_till_sites(p)) > 0;

// Start or extend a small hydrated plot. Breaking grass on candidate soil can also yield wheat seeds.
_ap_plant_new(p) -> (
    if(!_ap_food_short(p) || _ap_owned_farmland() >= global_ap_farm_limit ||
        _ap_horizontal_distance(_ap_cell(p), global_ap:'home') > global_ap_search_radius ^ 2, return(false));
    sites = filter(_ap_till_sites(p), _ap_tillable(p, _));
    if(length(sites) == 0, return(false));
    hoe = _ap_tool(p, 'hoe');
    if(_ap_new_seed(p) == null,
        if(global_ap:'grass_budget' <= 0, return(false));
        grass = filter(keys(global_ap:'graph'), _ap_horizontal_distance(_, _ap_cell(p)) <= 144 &&
            _ap_contains(['short_grass', 'fern'], str(block(_))) && !_ap_farm_skipped(_));
        for(sort_key(grass, [if(_ap_contains(sites, _ + [0, -1, 0]), 0, 1), _ap_distance(_, pos(p))]),
            if(_ap_break(p, _, 'farm'),
                global_ap:'grass_budget' += -1;
                return(true)
            );
            if(length(global_ap:'path') > 0, return(true));
            _ap_skip_farm(_)
        );
        return(false)
    );
    if(hoe == null, return(false));
    for(slice(sites, 0, min(4, length(sites))),
        soil = _;
        cell = soil + [0, 1, 0];
        if(!air(cell),
            if(_ap_break(p, cell, 'farm') || length(global_ap:'path') > 0, return(true));
            _ap_skip_farm(soil);
            continue()
        );
        if(_ap_use_block(p, soil, soil, 'farmland', 'till', hoe) || length(global_ap:'path') > 0 ||
            _ap_farm_retry(p, soil, soil), return(true));
        _ap_skip_farm(soil)
    );
    false
);

_ap_make_stew(p) -> (
    if(_ap_food_points(p) >= global_ap_food_reserve || _ap_mushroom_count(p) < 2 || _ap_count(p, 'bowl') == 0 ||
        global_ap:'furnace_screen' != null, return(false));
    _ap_require(_ap_craft(p, 'mushroom_stew'), 'Could not craft mushroom stew.');
    true
);

// Fishing: fish avoid visible players, so autoplay waits on a bank and strikes fish that come within reach.
_ap_fishing_area(cell) -> [floor(cell:0 / 32), floor(cell:2 / 32)];
_ap_area_exhausted(cell) -> (
    key = _ap_fishing_area(cell);
    has(global_ap:'fish_exhausted', key) && global_ap:'fish_exhausted':key > time()
);
_ap_exhaust_area(cell) -> put(get(global_ap, 'fish_exhausted'), _ap_fishing_area(cell), time() + 600000);

_ap_hunt_fish(p, prey) -> (
    aim = query(p, 'aim_target', prey, 3);
    reachable = aim != null && aim:'visible';
    here = _ap_cell(p);
    // Only short moves along the bank; a chase makes fish flee further.
    choices = if(reachable, [], filter(keys(global_ap:'banks'),
        _ap_walkable(_) && _ap_horizontal_distance(_ap_center(_), pos(prey)) <= 6.25 &&
        _ap_horizontal_distance(_, here) <= 16));
    if(!reachable && length(choices) == 0,
        if(global_ap:'hunt' == prey, _ap_abort(p));
        return(false)
    );
    if(global_ap:'hunt' != prey,
        global_ap:'hunt' = prey;
        global_ap:'hunt_since' = time();
        global_ap:'hunt_health' = query(prey, 'health')
    );
    if(time() - global_ap:'hunt_since' > 15000,
        put(get(global_ap, 'ignored_food'), prey ~ 'id', true);
        _ap_abort(p);
        return(false)
    );
    _ap_intent('Gather food: catching ' + query(prey, 'type'), false);
    if(reachable,
        global_ap:'path' = [];
        global_ap:'goal' = null;
        _ap_halt(p);
        _ap_strike(p, prey);
        _ap_combat_aim(p, prey, aim:'point');
        return(true)
    );
    goal = sort_key(choices, _ap_distance(_ap_center(_), pos(prey))):0;
    if(!_ap_navigate(p, goal),
        _ap_abort(p);
        return(false)
    );
    true
);

_ap_go_fishing(p) -> (
    shores = keys(global_ap:'banks');
    armed = _ap_tool(p, 'sword') != null || _ap_tool(p, 'axe') != null;
    rod = _ap_rod_available(p);
    if(length(shores) == 0 || (!armed && !rod), return(false));
    here = _ap_cell(p);
    trip = global_ap:'trip';
    at_target = trip != null && _ap_horizontal_distance(here, trip:'target') <= 16 ^ 2;
    if(at_target && trip:'phase' == 'go',
        trip:'phase' = 'fish';
        _ap_trace(p, 'food_trip_arrived', trip:'target')
    );
    // During a trip the session belongs to the target water, not to whatever area was crossed on the way.
    spot = if(at_target, trip:'target', here);
    if(_ap_area_exhausted(spot), return(false));
    fish = filter(entity_area('water_ambient', p, [24, 8, 24]),
        !has(global_ap:'ignored_food', _ ~ 'id') && _ap_is_fish(_) && _ap_prey(_));
    if(length(fish) == 0 && !at_target && !rod, return(false));
    area = _ap_fishing_area(spot);
    points = _ap_food_points(p);
    session = global_ap:'fishing';
    if(session == null || session:'area' != area,
        session = {'area' -> area, 'since' -> time(), 'points' -> points, 'stance' -> null};
        global_ap:'fishing' = session;
        _ap_trace(p, 'fishing_started', {'area' -> area, 'fish' -> length(fish), 'banks' -> length(shores)})
    );
    if(points > session:'points', session:'points' = points; session:'since' = time());
    // A rod keeps biting where no fish are visible, so it gets longer before the spot counts as exhausted.
    if(time() - session:'since' > if(rod, 180000, length(fish) == 0, 30000, 60000),
        _ap_exhaust_area(spot);
        _ap_trace(p, 'fishing_area_exhausted', {'area' -> area, 'fish' -> length(fish)});
        global_ap:'fishing' = null;
        return(false)
    );
    // Strike what is already in reach from the bank.
    if(armed, for(sort_key(fish, _ap_distance(pos(_), pos(p))),
        aim = query(p, 'aim_target', _, 3);
        if(aim != null && aim:'visible' && _ap_hunt(p, _), return(true))
    ));
    // Fish keep away from a player on the bank, so go into the water after them, provided a low bank to climb
    // back out on is within reach of where autoplay goes in.
    if(armed && length(fish) > 0 && _ap_swim_allowed(p),
        entry = sort_key(shores, _ap_distance(_ap_center(_), pos(p))):0;
        water = _ap_bank_surface(entry);
        if(water != null && _ap_swim_exit_at(water, 16) != null,
            _ap_swim_start(p, 'hunt');
            return(true)
        );
        global_ap:'swim_next' = time() + 60000;
        _ap_trace(p, 'swim_skipped', {'reason' -> 'no low bank to climb out on', 'bank' -> entry})
    );
    if(rod, return(_ap_rod_fish(p, session, shores, fish)));
    stance = _ap_fishing_stance(session, shores, fish, p);
    _ap_intent('Gather food: waiting on the bank for fish (' + length(fish) + ' in sight)', false);
    if(!_ap_at_waypoint(pos(p), stance, 0.18), return(_ap_navigate(p, stance)));
    _ap_halt(p);
    _ap_face_water(p, stance);
    true
);

_ap_fishing_stance(session, shores, fish, p) -> (
    stance = session:'stance';
    if(stance == null || !has(global_ap:'banks', stance) || !_ap_walkable(stance),
        stance = sort_key(shores,
            bank = _;
            [-length(filter(fish, _ap_horizontal_distance(pos(_), bank) <= 144)), _ap_distance(_ap_center(bank), pos(p))]):0;
        session:'stance' = stance
    );
    stance
);

_ap_face_water(p, stance) -> (
    water = _ap_bank_surface(stance);
    if(water == null, return(false));
    _ap_set_angles(p, _ap_look_angles(pos(p) + [0, p ~ 'eye_height', 0], _ap_center(water) + [0, 0.9, 0]))
);

// A rod is only used when it costs nothing extra: one is carried, or two string and the sticks for one.
_ap_rod_available(p) -> _ap_count(p, 'fishing_rod') > 0 || (_ap_count(p, 'string') >= 2 && _ap_stick_supply(p) >= 3);

// Casts from the bank and reels in when the bobber is pulled under by a bite.
_ap_rod_fish(p, session, shores, fish) -> (
    if(_ap_count(p, 'fishing_rod') == 0,
        _ap_intent('Gather food: making a fishing rod from carried string', false);
        if(_ap_count(p, 'stick') < 3,
            if(_ap_craft(p, 'stick') || _ap_make_planks(p), return(true));
            return(false)
        );
        return(_ap_craft_item(p, 'fishing_rod'))
    );
    if(global_ap:'table_owned' || global_ap:'craft_screen' != null, return(_ap_craft_item(p, null)));
    stance = _ap_fishing_stance(session, shores, fish, p);
    if(!_ap_at_waypoint(pos(p), stance, 0.18), return(_ap_navigate(p, stance)));
    _ap_halt(p);
    _ap_equip(p, _ap_find(p, _(stack) -> stack != null && stack:0 == 'fishing_rod'));
    bobber = first(sort_key(entity_area('fishing_bobber', p, [24, 16, 24]), _ap_distance(pos(_), pos(p))), true);
    now = tick_time();
    if(bobber == null,
        water = first(global_ap_directions, _ap_fishing_water(stance + _));
        if(water == null || (session:'reel_at' != null && now < session:'reel_at' + 10), return(true));
        // Aim out over the water, not at the bed within reach, so the use casts instead of clicking a block.
        if(!_ap_set_angles(p, _ap_look_angles(pos(p) + [0, p ~ 'eye_height', 0],
            _ap_center(stance) + water * 8 + [0, 0.5, 0])), return(true));
        if(query(p, 'trace', 4.5, 'blocks') != null,
            delete(global_ap:'banks', stance);
            session:'stance' = null;
            return(true)
        );
        _ap_intent('Gather food: casting the fishing rod', false);
        _ap_command(p, 'use once');
        session:'cast_at' = now;
        return(true)
    );
    if(session:'cast_at' == null, session:'cast_at' = now);
    _ap_intent('Gather food: waiting for a bite', false);
    in_water = liquid(pos(bobber));
    // A bite pulls the settled bobber sharply under; a cast that lands on ground or lasts too long is reeled in.
    bite = in_water && now - session:'cast_at' > 40 && query(bobber, 'motion'):1 < -0.12;
    if(bite || now - session:'cast_at' > 900 || (!in_water && query(bobber, 'on_ground')),
        _ap_command(p, 'use once');
        session:'reel_at' = now;
        if(bite, _ap_trace(p, 'fishing_rod_bite', pos(bobber)))
    );
    true
);

// Swimming. A hunt session goes into the water after fish and collects what they drop; every session ends by
// swimming back to the nearest bank that can be climbed from the surface. Being in water any other way starts an
// exit session at once, so autoplay never waits in water.
_ap_water(cell) -> loaded(cell) && liquid(cell) && str(block(cell)) != 'lava';

_ap_swim_allowed(p) -> p ~ 'health' >= 14 && p ~ 'hunger' > 6 && time() >= global_ap:'swim_next' &&
    !_ap_mine_below() && length(_ap_threats(p)) == 0;

_ap_swim_start(p, mode) -> (
    _ap_abort(p);
    _ap_close_crafting();
    _ap_close_furnace();
    global_ap:'swim' = {'mode' -> mode, 'since' -> time(), 'entry' -> _ap_cell(p), 'exit' -> null,
        'exit_at' -> 0, 'idle_since' -> time(), 'points' -> _ap_food_points(p)};
    _ap_trace(p, 'swim_started', {'mode' -> mode, 'at' -> _ap_cell(p)})
);

// Dry standing cells beside water whose floor is at most one block above the water surface.
_ap_swim_exit(p, radius) -> _ap_swim_exit_at(_ap_cell(p), radius);

_ap_swim_exit_at(here, radius) -> (
    surface = here;
    while(_ap_water(surface), 24, surface = surface + [0, 1, 0]);
    best = null;
    best_distance = null;
    for(range(-radius, radius + 1),
        dx = _;
        for(range(-radius, radius + 1),
            dz = _;
            distance = dx * dx + dz * dz;
            if(distance > radius * radius || (best != null && distance >= best_distance), continue());
            for([0, 1, -1],
                cell = [here:0 + dx, surface:1 + _, here:2 + dz];
                if(!_ap_water(cell) && _ap_walkable(cell) &&
                    first(global_ap_directions, _ap_water(cell + _) || _ap_water(cell + _ - [0, 1, 0])) != null,
                    best = cell;
                    best_distance = distance;
                    break()
                )
            )
        )
    );
    best
);

_ap_swim_finish(p, swim, reason) -> (
    caught = _ap_food_points(p) - swim:'points';
    global_ap:'swim' = null;
    global_ap:'hunt' = null;
    global_ap:'swim_next' = time() + if(caught > 0, 3000, 20000);
    _ap_halt(p);
    _ap_trace(p, 'swim_finished', {'reason' -> reason, 'food_gained' -> caught, 'at' -> _ap_cell(p)});
    _ap_survey_start(p)
);

_ap_swim_steer(p, target, vertical, limit) -> (
    here = pos(p);
    delta = target - here;
    horizontal = sqrt(delta:0 ^ 2 + delta:2 ^ 2);
    speed = min(limit, horizontal * 0.35);
    // Out of the water (stepping off a bank) gravity keeps working as usual.
    if(!_ap_water(_ap_cell(p)) && !_ap_water(_ap_cell(p) + [0, 1, 0]) && vertical != 0.42,
        vertical = (p ~ 'motion'):1);
    global_ap:'last_motion' = [if(horizontal > 0.01, delta:0 / horizontal * speed, 0), vertical,
        if(horizontal > 0.01, delta:2 / horizontal * speed, 0)];
    modify(p, 'motion', global_ap:'last_motion');
    global_ap:'moving' = true
);

_ap_swim_tick(p) -> (
    swim = global_ap:'swim';
    here = _ap_cell(p);
    wet = _ap_water(here) || _ap_water(here + [0, 1, 0]);
    if(swim == null,
        _ap_swim_start(p, 'exit');
        swim = global_ap:'swim'
    );
    if(!wet && p ~ 'on_ground' && (swim:'mode' == 'exit' || time() - swim:'since' > 4000),
        _ap_swim_finish(p, swim, if(swim:'mode' == 'exit', 'on land', 'left the water'));
        return()
    );
    eye = pos(p) + [0, p ~ 'eye_height', 0];
    head_wet = _ap_water(map(eye, floor(_)));
    air = p ~ 'air';
    if(tick_time() % 10 == 0, global_ap:'threats' = _ap_threats(p));
    if(swim:'mode' == 'hunt',
        reason = if(time() - swim:'since' > 60000, 'time', p ~ 'health' < 12, 'health',
            length(global_ap:'threats') > 0, 'danger',
            !_ap_food_short(p) && _ap_food_points(p) > swim:'points', 'enough food',
            _ap_horizontal_distance(here, swim:'entry') > 24 ^ 2, 'too far from the bank',
            time() - swim:'idle_since' > 8000, 'no fish nearby', null);
        if(reason != null,
            swim:'mode' = 'exit';
            _ap_trace(p, 'swim_leaving', {'reason' -> reason, 'food_gained' -> _ap_food_points(p) - swim:'points'})
        )
    );
    if(swim:'mode' == 'hunt',
        // Drops float up; pick them up before going after the next fish.
        drops = filter(entity_area('item', p, [10, 6, 10]), _ap_food_item(query(_, 'item'):0));
        fish = filter(entity_area('water_ambient', p, [16, 8, 16]),
            !has(global_ap:'ignored_food', _ ~ 'id') && _ap_is_fish(_) && _ap_prey(_));
        target = if(length(drops) > 0, sort_key(drops, _ap_distance(pos(_), pos(p))):0,
            length(fish) > 0, sort_key(fish, _ap_distance(pos(_), pos(p))):0, null);
        if(target != null,
            swim:'idle_since' = time();
            point = pos(target);
            _ap_intent('Gather food: swimming after ' + if(query(target, 'type') == 'item',
                query(target, 'item'):0, query(target, 'type')), false);
            // Stay at the surface when air runs low; dive only for a target clearly below and with air to spare.
            vertical = if(air < 200 && head_wet, 0.08, point:1 < pos(p):1 - 1 && air > 220, -0.08,
                point:1 > pos(p):1 + 0.5, 0.06, if(head_wet, 0.03, 0));
            if(query(target, 'type') != 'item',
                aim = query(p, 'aim_target', target, 3);
                if(aim != null && aim:'visible',
                    global_ap:'hunt' = target;
                    _ap_strike(p, target);
                    _ap_combat_aim(p, target, aim:'point');
                    _ap_swim_steer(p, point, vertical, 0.08);
                    return()
                )
            );
            if(query(target, 'type') != 'item', _ap_combat_aim(p, target, null),
                _ap_set_angles(p, _ap_look_angles(eye, point)));
            _ap_swim_steer(p, point, vertical, if(wet, 0.15, 0.12));
            return()
        );
        _ap_intent('Gather food: looking for fish in the water', false);
        _ap_swim_steer(p, pos(p), if(head_wet, 0.04, 0), 0);
        return()
    );
    // Exit: surface first, then swim to the nearest climbable bank and step up onto it.
    if(swim:'exit' == null || tick_time() >= swim:'exit_at' || !_ap_walkable(swim:'exit'),
        swim:'exit' = _ap_swim_exit(p, 10);
        if(swim:'exit' == null, swim:'exit' = _ap_swim_exit(p, 20));
        swim:'exit_at' = tick_time() + 40
    );
    exit = swim:'exit';
    _ap_intent('Navigate: swimming back to land', false);
    if(exit == null,
        // No bank in sight: keep the head above water and drift toward where the session started.
        _ap_swim_steer(p, _ap_center(swim:'entry'), if(head_wet, 0.08, 0.02), 0.12);
        return()
    );
    goal = _ap_center(exit);
    close = _ap_horizontal_distance(pos(p), goal) < 1.6 ^ 2;
    vertical = if(head_wet, 0.08, close && exit:1 > pos(p):1 - 0.2, 0.42, 0.02);
    _ap_set_angles(p, _ap_look_angles(eye, goal + [0, 1.5, 0]));
    _ap_swim_steer(p, goal, vertical, if(close, 0.1, 0.15))
);

// Looking around: sample the visible terrain surface within render distance, as a player would see it.
// A column is visible when its top rises above every surface nearer along the same line of sight.
_ap_scan_wanted(p) -> (
    last = global_ap:'last_scan';
    _ap_trip_allowed(p) && (last == null || time() > last:1 || _ap_horizontal_distance(last:0, _ap_cell(p)) > 32 ^ 2)
);

_ap_scan_start(p) -> (
    range = min(global_ap_scan_range, 16 * system_info('game_view_distance'));
    global_ap:'last_scan' = [_ap_cell(p), time() + 600000];
    global_ap:'scan' = {
        'origin' -> pos(p) + [0, p ~ 'eye_height', 0], 'done' -> {}, 'water' -> {}, 'range' -> range,
        'phase' -> 'look', 'candidates' -> [], 'found' -> [], 'since' -> tick_time()
    };
    _ap_trace(p, 'terrain_scan_started', {'range' -> range});
    true
);

_ap_scan_ray(scan, yaw) -> (
    origin = scan:'origin';
    dx = -sin(yaw);
    dz = cos(yaw);
    horizon = -1000;
    distance = 2;
    while(distance <= scan:'range', 200,
        column = [floor(origin:0 + dx * distance), floor(origin:1), floor(origin:2 + dz * distance)];
        if(!loaded(column), break());
        height = top('motion', column);
        slope = (height - origin:1) / distance;
        if(slope >= horizon,
            horizon = slope;
            surface = [column:0, height - 1, column:2];
            key = [column:0, column:2];
            if(!has(scan:'water', key) && liquid(surface) && str(block(surface)) != 'lava',
                put(get(scan, 'water'), key, [surface, distance, height - top('ocean_floor', column)]))
        );
        distance += if(distance < 24, 1, distance < 64, 2, 3)
    )
);

_ap_water_run(surface, step) -> (
    count = 0;
    loop(48,
        column = surface + step * (_ + 1);
        if(!loaded(column) || top('motion', column) != surface:1 + 1 || !liquid(column) ||
            str(block(column)) == 'lava', break());
        count += 1
    );
    count
);

// A river is a channel: narrow across, long along its course. Elongated lakes are usually shorter.
// Fish are only counted within entity view range of the player, as a player would see them.
_ap_water_shape(p, sample) -> (
    surface = sample:0;
    spans = map([[1, 0, 0], [0, 0, 1], [1, 0, 1], [1, 0, -1]],
        (1 + _ap_water_run(surface, _) + _ap_water_run(surface, _ * -1)) * if(_:0 != 0 && _:2 != 0, 1.41, 1));
    width = min(spans);
    span = max(spans);
    kind = if(width >= 3 && width <= 24 && span >= max(48, 3 * width), 'river',
        width > 24 && span >= 48, 'open', null);
    if(kind == null, return(null));
    fish = if(_ap_horizontal_distance(surface, _ap_cell(p)) > 64 ^ 2, 0,
        length(filter(entity_area('water_ambient', surface, [16, 8, 16]), _ap_is_fish(_))));
    {'pos' -> surface, 'kind' -> kind, 'width' -> round(width), 'length' -> round(span), 'depth' -> sample:2,
        'fish' -> fish}
);

_ap_scan_tick(p) -> (
    scan = global_ap:'scan';
    _ap_halt(p);
    if(scan:'phase' == 'look',
        _ap_intent('Search: looking over the terrain for rivers', false);
        view = (_ap_rotation(p ~ 'location')):0;
        pending = filter(range(72), !has(scan:'done', _) && _ap_angle_distance(_ * 5, view) <= 40);
        for(slice(sort_key(pending, _ap_angle_distance(_ * 5, view)), 0, min(3, length(pending))),
            _ap_scan_ray(scan, _ * 5);
            put(get(scan, 'done'), _, true)
        );
        if(length(scan:'done') >= 72,
            samples = sort_key(filter(values(scan:'water'), _:2 >= 2), _:1);
            chosen = [];
            for(samples,
                sample = _;
                if(length(chosen) < 8 && first(chosen, _ap_horizontal_distance(_:0, sample:0) < 256) == null,
                    put(chosen, null, sample))
            );
            scan:'candidates' = chosen;
            scan:'phase' = 'classify';
            global_ap:'look_target' = null;
            return()
        );
        // Keep sweeping one way; bins are sampled as they enter the view.
        if(length(pending) <= 3, _ap_set_angles(p, [view + 45, 10]));
        _ap_require(tick_time() - scan:'since' < 600, 'Looking around made no progress.');
        return()
    );
    _ap_intent('Search: judging the shape of distant water', false);
    if(length(scan:'candidates') > 0,
        shape = _ap_water_shape(p, scan:'candidates':0);
        delete(scan:'candidates', 0);
        if(shape != null, put(get(scan, 'found'), null, shape));
        return()
    );
    waters = global_ap:'navigation':'waters';
    for(scan:'found',
        found = _;
        index = first(range(length(waters)), _ap_horizontal_distance(waters:_:'pos', found:'pos') < 576);
        if(index == null, put(waters, null, found),
            found:'kind' == 'river' || waters:index:'kind' != 'river', waters:index = found)
    );
    navigation = global_ap:'navigation';
    navigation:'waters' = slice(sort_key(waters, _ap_horizontal_distance(_:'pos', global_ap:'home')),
        0, min(16, length(waters)));
    global_ap:'scan' = null;
    _ap_trace(p, 'terrain_scan_finished', {'visible_water' -> length(scan:'water'), 'water_bodies' -> scan:'found'});
    _ap_save(p)
);

// Trips to water seen from afar may leave the usual search radius; autoplay returns home afterwards.
_ap_search_limit() -> if(global_ap:'trip' != null, global_ap_trip_radius, _ap_caving(), global_ap_cave_radius,
    global_ap_search_radius);

_ap_trip_allowed(p) -> !global_ap:'table_owned' && !global_ap:'furnace_owned' &&
    global_ap:'borrowed_smelt' == null && length(global_ap:'mining_route') == 0 && global_ap:'tree' == null &&
    (_ap_tool(p, 'sword') != null || _ap_tool(p, 'axe') != null);

_ap_water_target(p) -> (
    here = _ap_cell(p);
    choices = filter(global_ap:'navigation':'waters', !_ap_area_exhausted(_:'pos') &&
        _ap_horizontal_distance(_:'pos', global_ap:'home') <= (global_ap_trip_radius - 8) ^ 2);
    if(length(choices) == 0, null,
        sort_key(choices, [if(_:'fish' > 0, 0, 1), if(_:'kind' == 'river', 0, 1),
            _ap_horizontal_distance(_:'pos', here)]):0)
);

_ap_trip_progress(trip, here, goal) -> (
    distance = _ap_horizontal_distance(here, goal);
    if(trip:'best' == null || distance < trip:'best' - 4,
        trip:'best' = distance;
        trip:'progress_at' = time()
    );
    time() - trip:'progress_at' < 60000
);

_ap_start_trip(p, water) -> (
    global_ap:'trip' = {'target' -> water:'pos', 'kind' -> water:'kind', 'phase' -> 'go',
        'best' -> null, 'progress_at' -> time()};
    global_ap:'fishing' = null;
    _ap_trace(p, 'food_trip_started', water)
);

_ap_trip_go(p) -> (
    trip = global_ap:'trip';
    if(trip:'phase' == 'return', return(_ap_trip_return(p)));
    target = trip:'target';
    here = _ap_cell(p);
    if(_ap_horizontal_distance(here, target) <= 12 ^ 2 && length(global_ap:'banks') > 0,
        if(trip:'phase' == 'go',
            trip:'phase' = 'fish';
            _ap_trace(p, 'food_trip_arrived', target)
        );
        return(false)
    );
    if(!_ap_trip_progress(trip, here, target),
        _ap_trace(p, 'food_trip_abandoned', target);
        _ap_exhaust_area(target);
        return(_ap_trip_return(p))
    );
    _ap_head_for(p, _ap_center(target), 'Search: heading for the ' + if(trip:'kind' == 'river', 'river', 'open water') +
        ' seen ' + round(sqrt(_ap_horizontal_distance(here, target))) + ' blocks away', 'the water seen from afar');
    true
);

_ap_trip_return(p) -> (
    trip = global_ap:'trip';
    home = global_ap:'home';
    here = _ap_cell(p);
    if(trip:'phase' != 'return',
        trip:'phase' = 'return';
        trip:'best' = null;
        trip:'progress_at' = time();
        global_ap:'fishing' = null;
        _ap_trace(p, 'food_trip_returning', home)
    );
    if(_ap_horizontal_distance(here, home) <= (global_ap_search_radius - 8) ^ 2 ||
        !_ap_trip_progress(trip, here, home),
        _ap_trace(p, 'food_trip_finished', {'home_distance' -> sqrt(_ap_horizontal_distance(here, home))});
        global_ap:'trip' = null;
        _ap_survey_start(p);
        return(true)
    );
    _ap_head_for(p, [home:0 + 0.5, p ~ 'y', home:2 + 0.5], 'Navigate: returning home from the water', 'home');
    true
);

_ap_scaffolded(tree) -> tree != null && tree:'scaffold' != null && length(tree:'scaffold') > 0;

// Builds a short temporary pillar from a stance near the tree when its remaining logs are out of reach.
_ap_tree_pillar(p, tree, logs) -> (
    scaffold = if(tree:'scaffold' == null, [], tree:'scaffold');
    pillars = if(tree:'pillars' == null, 0, tree:'pillars');
    if(length(scaffold) >= 8, return(false));
    here = _ap_cell(p);
    eye = p ~ 'eye_height';
    // An existing pillar is only ever extended from its top; otherwise it is taken down before a new one.
    if(length(scaffold) > 0,
        if(first(scaffold, _:'pos' == here + [0, -1, 0]) == null, return(false));
        nodes = [here]
    ,
        if(pillars >= 3, return(false));
        root = tree:'root';
        nodes = filter(keys(global_ap:'graph'), abs(_:0 - root:0) <= 8 && abs(_:2 - root:2) <= 8);
        if(!_ap_contains(nodes, here), put(nodes, null, here))
    );
    best = null;
    best_score = null;
    for(nodes,
        base = _;
        if(_ap_walkable(base) && !_ap_contains(global_ap:'mining_route', base) && _ap_build_area_safe(base) &&
            _ap_safe_floor(base + [0, -1, 0]) && !_ap_interactive(base + [0, -1, 0]) &&
            all([1, 2, 3], cell = base + [0, _, 0]; _ap_clear(cell) || _ap_safe_dig(p, cell, false)),
            for(logs,
                if(_ap_horizontal_distance(base, _) <= 6.25,
                    h = _ap_pillar_height(base, _, eye);
                    if(h != null && h >= 1 && length(scaffold) + h <= 8,
                        score = h * 1000 + _ap_distance(_ap_center(base), pos(p));
                        if(best_score == null || score < best_score, best = base; best_score = score)
                    )
                )
            )
        )
    );
    if(best == null, return(false));
    if(best != here,
        _ap_wood_intent('walking to a spot below the high logs');
        return(_ap_navigate(p, best))
    );
    if(!p ~ 'on_ground', return(true));
    if(_ap_building_slot(p) == null,
        _ap_wood_intent('gathering blocks for a temporary pillar');
        if(_ap_gather_building(p), return(true));
        return(_ap_make_planks(p))
    );
    if(!_ap_pillar(p, 'tree'), return(false));
    if(length(scaffold) == 0, tree:'pillars' = pillars + 1);
    tree:'log_stalled' = 0;
    _ap_trace(p, 'tree_pillar_started', {'root' -> tree:'root', 'base' -> here, 'scaffold' -> length(scaffold)});
    _ap_save(p);
    true
);

// Takes temporary tree pillar blocks down again, top first, dropping one block at a time.
_ap_remove_scaffold(p, tree) -> (
    scaffold = tree:'scaffold';
    if(scaffold == null || length(scaffold) == 0, return(false));
    kept = filter(scaffold, loaded(_:'pos') && str(block(_:'pos')) == _:'item');
    if(length(kept) != length(scaffold),
        tree:'scaffold' = kept;
        _ap_save(p);
        if(length(kept) == 0,
            _ap_trace(p, 'scaffold_removed', {'root' -> tree:'root'});
            // Back on the ground: rebuild the walkable graph that the pillar top was cut off from.
            _ap_survey_start(p);
            return(true)
        )
    );
    if(!p ~ 'on_ground', return(true));
    for(sort_key(kept, -(_:'pos':1)),
        if(_ap_break(p, _:'pos', 'scaffold') || length(global_ap:'path') > 0, return(true))
    );
    _ap_trace(p, 'scaffold_left', {'root' -> tree:'root', 'blocks' -> map(kept, _:'pos')});
    tree:'scaffold' = [];
    _ap_save(p);
    false
);

_ap_choose_tree(p) -> (
    loop(3,
        if(length(global_ap:'candidates') == 0, return(false));
        root = global_ap:'candidates':0;
        delete(global_ap:'candidates', 0);
        if(global_ap:'working_focus' && _ap_horizontal_distance(root, global_ap:'home') > 144, continue());
        if(first(global_ap:'pending_trees',
            _:'dimension' == current_dimension() && _:'root' == root) != null, continue());
        tree = _ap_tree(root, keys(global_ap:'graph'), p ~ 'eye_height');
        if(tree != null,
            tree:'focus' = global_ap:'working_focus';
            global_ap:'tree' = tree;
            global_ap:'leaf_since' = 0;
            _ap_save(p);
            return(true)
        )
    );
    true
);

_ap_work(p) -> (
    _ap_require(length(filter(_ap_inventory(p), _ == null)) > 0, 'Inventory is full.');
    if(global_ap:'survey' != null, _ap_survey_tick(p); return());
    tree = global_ap:'tree';
    if(tree == null,
        _ap_wood_intent('looking for a reachable tree');
        if(!_ap_choose_tree(p),
            if(!global_ap:'working_focus',
                _ap_explore(p, 'wood')
            ,
                // Nothing to cut in the focus area: routine upkeep may use the next 15 seconds.
                global_ap:'focus_idle_until' = time() + 15000;
                _ap_trace(p, 'focus_idle', {'focus' -> global_ap:'focus', 'home' -> global_ap:'home'});
                _ap_intent('Wait: no safely reachable trees near the wood collection area', false)
            )
        );
        return()
    );
    _ap_require(tree:'dimension' == current_dimension(), 'The unfinished tree is in a different dimension.');
    if(_ap_distance(tree:'root', pos(p)) > 100,
        _ap_towards(p, tree:'root', 'the unfinished tree');
        return()
    );
    // Drops on the ground cannot be reached from a pillar top; pick them up once it is taken down.
    if(!_ap_scaffolded(tree) && _ap_loot(p, tree), return());
    logs = filter(tree:'logs', str(block(_)) == tree:'log');
    if(length(logs) > 0,
        _ap_wood_intent(length(logs) + ' logs remaining');
        now = time();
        if(tree:'log_count' != length(logs),
            tree:'log_count' = length(logs);
            tree:'log_stalled' = 0
        , tree:'log_seen' != null && now - tree:'log_seen' < 10000,
            // Only time spent retrying this tree counts; long gaps belong to other tasks.
            tree:'log_stalled' = tree:'log_stalled' + (now - tree:'log_seen')
        );
        tree:'log_seen' = now;
        stalled = tree:'log_stalled' >= 45000;
        // Direct attempts that have not cut a log for a while (e.g. repeatedly blocked moves) give way to a pillar.
        if(!stalled,
            targets = sort_key(logs, _ap_distance(_, pos(p)));
            for(targets,
                if(_ap_break(p, _, 'wood') || length(global_ap:'path') > 0, return())
            );
            // A leaf may obscure a log even though every log is in geometric reach.
            if(first(logs, log = _; first(keys(global_ap:'graph'),
                _ap_box_distance(_ap_center(_) + [0, p ~ 'eye_height', 0], log, log + [1, 1, 1]) <= 20.25) != null) != null,
                for(filter(tree:'leaves', block_tags(_, 'leaves') && block_state(_, 'persistent') == 'false'),
                    if(_ap_break(p, _, 'leaves') || length(global_ap:'path') > 0, return())
                )
            )
        );
        if(_ap_tree_pillar(p, tree, logs), return());
        if(_ap_remove_scaffold(p, tree), return());
        if(stalled,
            _ap_trace(p, 'tree_logs_abandoned', {'root' -> tree:'root', 'logs' -> logs});
            tree:'logs' = filter(tree:'logs', !_ap_contains(logs, _));
            _ap_save(p);
            return()
        );
        throw('No unobstructed route to the remaining logs.')
    );
    if(_ap_remove_scaffold(p, tree), return());
    if(global_ap:'leaf_since' == 0, global_ap:'leaf_since' = time());
    unplanted = filter(tree:'roots', !_ap_contains(tree:'planted', _));
    for(unplanted,
        if(str(block(_)) == tree:'sapling', put(get(tree, 'planted'), null, _))
    );
    unplanted = filter(tree:'roots', !_ap_contains(tree:'planted', _));
    if(length(unplanted) > 0 && _ap_count(p, tree:'sapling') >= length(unplanted),
        root = unplanted:0;
        _ap_require(air(root) && _ap_soil(root + [0, -1, 0]),
            'A replanting position is occupied or its soil was removed.');
        _ap_use_block(p, root + [0, -1, 0], root, tree:'sapling', 'plant',
            _ap_find(p, _(stack, outer(tree)) -> stack != null && stack:0 == tree:'sapling'));
        return()
    );
    if(length(unplanted) == 0 && time() - global_ap:'leaf_since' >= 15000,
        global_ap:'tree' = null;
        _ap_save(p);
        _ap_survey_start(p);
        return()
    );
    leaves = filter(tree:'leaves', block_tags(_, 'leaves') && block_state(_, 'persistent') == 'false');
    for(sort_key(leaves, _ap_distance(_, pos(p))),
        if(_ap_break(p, _, 'leaves') || length(global_ap:'path') > 0, return())
    );
    if(length(unplanted) > 0,
        _ap_wood_intent('waiting for ' + length(unplanted) + ' saplings');
        if(time() - global_ap:'leaf_since' >= 90000,
            // Another tree of this kind can supply saplings; come back to replant once they are carried.
            if(length(global_ap:'pending_trees') < 16,
                _ap_trace(p, 'tree_awaiting_saplings', {'root' -> tree:'root', 'sapling' -> tree:'sapling',
                    'missing' -> length(unplanted)});
                _ap_stash_tree(p);
                _ap_survey_start(p)
            ,
                _ap_blocked('Blocked: need ' + length(unplanted) + ' ' + tree:'sapling' + ' for replanting')
            )
        );
        return()
    );
    _ap_wood_intent('waiting for remaining leaf drops')
);

_ap_ready(p) -> (
    _ap_halt(p);
    global_ap:'look_target' = null;
    global_ap:'reason' = 'essentials ready';
    _ap_intent('Ready: tools, furnace, food and torches stocked', false)
);

_ap_gather_wood(p, reason) -> (
    if(_ap_return_surface(p), return());
    global_ap:'wood_reason' = reason;
    tree = global_ap:'tree';
    // Finished trees wait for replanting later, but never while standing on their temporary pillar.
    if(tree != null && all(tree:'logs', str(block(_)) != tree:'log') && !_ap_scaffolded(tree), _ap_stash_tree(p));
    _ap_work(p)
);

_ap_focus_craft(p) -> if(_ap_tool(p, 'axe') == null,
    if(_ap_resource_count(p, 'stone') >= 3, 'stone_axe', 'wooden_axe'));

// A selected focus runs before routine upkeep. Upkeep goes first only when urgent (hunger with no food),
// already under way (a mine, a placed table or furnace) or while the focus has nothing to do.
_ap_focus(p) -> (
    global_ap:'reason' = 'harvesting wood';
    if(_ap_return_surface(p), return(true));
    // An unfuelled furnace waits for the logs this focus collects anyway.
    if(global_ap:'need_fuel' && _ap_fuel_slot(p) != null, global_ap:'need_fuel' = false);
    if((global_ap:'furnace_owned' || global_ap:'borrowed_smelt' != null || global_ap:'furnace_screen' != null) &&
        !global_ap:'need_fuel' && _ap_smelt_tick(p), return(true));
    // Finish what the placed table can make now, then pick it up rather than leaving it behind.
    if(global_ap:'table_owned' && (_ap_tools_tick(p) || _ap_craft_item(p, null)), return(true));
    if((p ~ 'hunger' <= 6 || p ~ 'health' < 12) && _ap_food_points(p) == 0 &&
        _ap_provision_food(p, 'local'), return(true));
    idle = global_ap:'focus_idle_until';
    if(idle > time(), return(false));
    if(idle != 0,
        // Saplings may have grown meanwhile; look again before deciding there is still nothing to cut.
        global_ap:'focus_idle_until' = 0;
        _ap_survey_start(p);
        return(true)
    );
    global_ap:'mining_resource' = null;
    global_ap:'mining_target' = null;
    axe = _ap_focus_craft(p);
    if(axe != null && (_ap_table_upkeep(p) || _ap_craft_item(p, axe)), return(true));
    _ap_focus_wood(p)
);

_ap_focus_wood(p) -> (
    global_ap:'working_focus' = true;
    if(global_ap:'tree' != null || _ap_pending_tree(p),
        global_ap:'wood_reason' = if(bool(global_ap:'tree':'focus'), 'Collect wood', 'Finish tree');
        _ap_work(p);
        return(true)
    );
    home = global_ap:'home';
    if(_ap_horizontal_distance(pos(p), home) > 100,
        _ap_towards(p, [home:0, p ~ 'y', home:2], 'the wood collection area');
        return(true)
    );
    global_ap:'wood_reason' = 'Collect wood';
    _ap_work(p);
    time() >= global_ap:'focus_idle_until'
);

// Mining strategies ('caving' and 'branch'). Phases: prepare on the surface -> descend -> mine, then
// ascend -> deliver to the surface chest -> prepare again -> return down the saved route.
_ap_mining_focus() -> global_ap:'focus' == 'caving' || global_ap:'focus' == 'branch';

_ap_mine_below() -> _ap_mining_focus() && global_ap:'mine' != null &&
    _ap_contains(['descend', 'mine'], global_ap:'mine':'phase');

// Below ground for cave mining, or on the way up and back down; caves are explored further from the entrance.
_ap_caving() -> global_ap:'focus' == 'caving' && global_ap:'mine' != null &&
    _ap_contains(['descend', 'mine', 'ascend', 'return'], global_ap:'mine':'phase');

_ap_mine_intent(message) ->
    _ap_intent(if(global_ap:'focus' == 'branch', 'Branch mining', 'Cave mining') + ': ' + message, true);

_ap_new_mine(style, previous) -> {
    'style' -> style, 'phase' -> 'prepare', 'reason' -> 'prepare', 'after' -> 'prepare', 'resume' -> 'descend',
    'chests' -> if(previous != null && type(previous:'chests') == 'list', previous:'chests', []),
    'route' -> [], 'route_index' -> 0, 'route_left' -> 0, 'failures' -> 0, 'lost' -> false, 'finished' -> false,
    'delivered' -> tick_time(), 'tunnel' -> {}, 'tunnel_steps' -> 0, 'vein' -> [], 'stairs_tried' -> [],
    // Explored cave areas stay explored for the next trip down, even with a fresh mine.
    'explored' -> if(previous != null && type(previous:'explored') == 'map', previous:'explored', {})
};

_ap_turn(d) -> [0 - d:2, 0, d:0];

_ap_open_sky(cell) -> loaded(cell) && top('terrain', cell) <= cell:1;

// Open sky alone is not enough: a ravine floor or the miner's own escape shaft also sees the sky.
_ap_mine_at_surface(cell) -> _ap_open_sky(cell) && cell:1 >= global_ap:'home':1 - 12 &&
    first(global_ap_directions, side = cell + _; loaded(side) && top('terrain', side) <= cell:1 + 1) != null;

// Well below the starting point with no sky overhead; a roofed house at home never counts.
_ap_underground(p) -> (
    here = _ap_cell(p);
    loaded(here) && !_ap_open_sky(here) && sky_light(here) == 0 && here:1 <= global_ap:'home':1 - 4
);

_ap_stick_supply(p) -> reduce(_ap_inventory(p), _a + if(_ == null, 0, _:0 == 'stick', _:1,
    item_tags(_:0, 'planks'), 2 * _:1, item_tags(_:0, 'logs'), 8 * _:1, 0), 0);

_ap_can_make_torches(p) -> _ap_resource_count(p, 'coal') > 0 && _ap_stick_supply(p) > 0;

_ap_armor_wanted(p) -> first(keys(global_ap_armor),
    _ap_equipped_armor_score(p, _) < global_ap_tools:'copper':0) != null;

_ap_branch_level() -> (
    mine = global_ap:'mine';
    if(mine:'depth' != null, return(mine:'depth'));
    max(system_info('world_bottom') + 11, min(global_ap_branch_level, global_ap:'home':1 - 12))
);

_ap_cave_floor() -> system_info('world_bottom') + 10;

// Where the current mine started; its spoils chests and entrance are near it. Mines saved before this was
// remembered use their first chest, which was placed next to the entrance.
_ap_mine_home(p) -> (
    mine = global_ap:'mine';
    if(mine == null || mine:'phase' == 'done', return(null));
    if(_ap_valid_cell(mine:'home') && mine:'home_dimension' == p ~ 'dimension', return(mine:'home'));
    chest = first(mine:'chests', _:'dimension' == p ~ 'dimension' && _ap_valid_cell(_:'pos'));
    if(chest == null, null, chest:'pos')
);

// Everything not needed below ground goes to the chest. The best tool of each kind (and a spare pickaxe), armor,
// food, torches, a stack of logs, a stack of coal and two stacks of building blocks stay, as does iron or copper
// still needed for upgrades.
_ap_mine_spoil_slots(p) -> (
    stacks = _ap_inventory(p);
    keep = {};
    blocks = 0;
    coal = 0;
    logs = 0;
    for(['pickaxe', 'axe', 'sword', 'shovel', 'hoe'],
        kind = _;
        ranked = sort_key(filter(range(36), stacks:_ != null && _ap_tool_score(stacks:_, kind) >= 0),
            -_ap_tool_score(stacks:_, kind));
        for(slice(ranked, 0, min(length(ranked), if(kind == 'pickaxe', 2, 1))), put(keep, _, true))
    );
    for(sort_key(filter(range(36), stacks:_ != null), -(stacks:_:1)),
        slot = _;
        stack = stacks:slot;
        item = stack:0;
        if(has(keep, slot), continue());
        if((_ap_reserved_pick(stack) && _ap_pick_rank(p) < global_ap_tools:(_ap_tool_material(stack, 'pickaxe')):0) ||
            first(keys(global_ap_armor), _ap_armor_score(stack, _) >= 0) != null ||
            _ap_food_item(item) || item_tags(item, 'planks') ||
            _ap_contains(['torch', 'stick', 'crafting_table', 'furnace', 'chest', 'leaf_litter', 'shield'], item) ||
            first(['iron', 'copper'], (item == 'raw_' + _ || item == _ + '_ingot') && _ap_metal_needed(p, _)) != null,
            put(keep, slot, true)
        , item_tags(item, 'logs'),
            if(logs < global_ap_mine_logs, put(keep, slot, true); logs += stack:1)
        , _ap_contains(['coal', 'charcoal'], item),
            if(coal < global_ap_mine_coal, put(keep, slot, true); coal += stack:1)
        , _ap_building_stack(stack),
            if(blocks + stack:1 <= global_ap_mine_blocks, put(keep, slot, true); blocks += stack:1)
        )
    );
    filter(range(36), stacks:_ != null && !has(keep, _))
);

// With a nearly full inventory below ground, spare stone, dirt and rotten flesh are thrown away, as a player
// would, instead of a trip up to the chest. The stack goes in the most open direction away from where the miner is
// heading, so it lands out of pickup reach, and not again near the same spot right after. The kept two stacks of
// building blocks are never thrown.
_ap_mine_junk_slots(p) -> (
    stacks = _ap_inventory(p);
    sort_key(filter(_ap_mine_spoil_slots(p), _ap_contains(global_ap_junk, stacks:_:0)), -stacks:_:1)
);

_ap_mine_discard(p) -> (
    stacks = _ap_inventory(p);
    if(length(filter(stacks, _ == null)) > 3 || !p ~ 'on_ground',
        global_ap:'toss' = null; global_ap:'toss_wait' = null; return(false));
    junk = _ap_mine_junk_slots(p);
    if(length(junk) == 0, global_ap:'toss' = null; global_ap:'toss_wait' = null; return(false));
    here = _ap_cell(p);
    if(global_ap:'toss' == null,
        last = global_ap:'last_toss';
        if(last != null && tick_time() - last:1 < 400 && _ap_distance(last:0, here) < 16, return(false));
        if(global_ap:'toss_wait' == null, global_ap:'toss_wait' = tick_time());
        heading = if(global_ap:'goal' != null, global_ap:'goal' - here, [0, 0, 0]);
        up = [0, 1, 0];
        options = map(range(8),
            yaw = _ * 45;
            dir = [-sin(yaw), 0, cos(yaw)];
            run = 0;
            while(run < 4 && (cell = map(_ap_center(here) + dir * (run + 1), floor(_)); _ap_clear(cell) && _ap_clear(cell + up)),
                4, run += 1);
            [yaw, run, dir:0 * heading:0 + dir:2 * heading:2]);
        best = sort_key(options, [-_:1, _:2]):0;
        if(best:1 < 3 && tick_time() - global_ap:'toss_wait' < 600, return(false));
        global_ap:'toss' = [[best:0, -15], tick_time()]
    );
    slot = junk:0;
    _ap_halt(p);
    _ap_mine_intent('throwing away spare ' + stacks:slot:0);
    if(!_ap_set_angles(p, global_ap:'toss':0) && tick_time() - global_ap:'toss':1 < 40, return(true));
    dropped = drop_item(p, slot);
    _ap_trace(p, 'junk_tossed', {'item' -> stacks:slot:0, 'count' -> dropped, 'pos' -> here,
        'yaw' -> global_ap:'toss':0:0});
    global_ap:'last_toss' = [here, tick_time()];
    // Thrown junk must not be taken for the drops of a recent kill.
    global_ap:'kill' = null;
    global_ap:'toss' = null;
    global_ap:'toss_wait' = null;
    true
);

_ap_mine_need(p) -> (
    free = length(filter(_ap_inventory(p), _ == null));
    spoils = length(_ap_mine_spoil_slots(p));
    if(free < 8 && spoils > 0 && _ap_mine_chest(p) != null, return('space'));
    if(free < 3 && spoils == 0, return('full'));
    if(!_ap_equipment_ready(p), return('tools'));
    if(_ap_meal_count(p) < global_ap_mine_meals, return('food'));
    if(_ap_count(p, 'torch') < global_ap_mine_torches, return('torches'));
    if(_ap_stick_supply(p) < global_ap_mine_sticks, return('wood'));
    if(_ap_mine_chest(p) == null, return('chest'));
    if(global_ap:'table_owned' || global_ap:'furnace_owned' || global_ap:'borrowed_smelt' != null, return('stations'));
    if(_ap_count(p, 'crafting_table') == 0, return('table'));
    null
);

// Tools, meals, torches and placed workstations are handled by the essentials planner with mining targets.
_ap_mine_prepare(p, mine) -> (
    if(length(global_ap:'mining_route') > 0 || _ap_underground(p),
        mine:'reason' = 'prepare';
        mine:'after' = 'prepare';
        mine:'lost' = length(global_ap:'mining_route') == 0;
        mine:'route_since' = time();
        mine:'phase' = 'ascend';
        return(true)
    );
    need = _ap_mine_need(p);
    if(need == null,
        if(!_ap_valid_cell(mine:'home'),
            mine:'home' = global_ap:'home';
            mine:'home_dimension' = p ~ 'dimension'
        );
        // A known staircase down to the branch level beats walking back to an unfinished staircase of its own.
        saved = mine:'route';
        if(mine:'style' == 'branch' && mine:'resume' == 'descend' && length(saved) > 0 &&
            first(global_ap:'navigation':'mines', _:'bottom':1 <= _ap_branch_level() + 1 &&
                _:'bottom':1 <= saved:(length(saved) - 1):1 - 8) != null,
            _ap_trace(p, 'mining_route_replaced', {'depth' -> saved:(length(saved) - 1):1});
            mine:'route' = []
        );
        mine:'phase' = if(length(mine:'route') > 0, 'return', 'descend');
        mine:'route_index' = 0;
        mine:'route_since' = time();
        mine:'failures' = 0;
        mine:'finished' = false;
        // The entrance starts the trail back up, even when the way down is a walkable cave mouth.
        if(mine:'phase' == 'descend' && length(global_ap:'mining_route') == 0,
            put(get(global_ap, 'mining_route'), null, _ap_cell(p)));
        _ap_trace(p, 'mining_prepared', {'style' -> mine:'style', 'phase' -> mine:'phase',
            'meals' -> _ap_meal_count(p), 'torches' -> _ap_count(p, 'torch'), 'chests' -> length(mine:'chests')});
        _ap_save(p);
        return(true)
    );
    global_ap:'reason' = 'preparing for mining: ' + need;
    if(need == 'full',
        _ap_blocked('Blocked: the inventory is full of mining supplies; free a few slots');
        return(true)
    );
    if(need == 'space', mine:'after' = 'prepare'; mine:'phase' = 'deliver'; return(true));
    if(need == 'wood', _ap_gather_wood(p, 'Prepare mining'); return(true));
    if(need == 'chest', return(_ap_mine_place_chest(p)));
    if(need == 'table',
        planks = reduce(_ap_inventory(p), _a + if(_ != null && item_tags(_:0, 'planks'), _:1, 0), 0);
        if(planks >= 4,
            _ap_close_crafting();
            _ap_close_furnace();
            _ap_require(_ap_craft(p, 'crafting_table'), 'Could not craft a crafting table to carry.');
            return(true)
        );
        if(!_ap_make_planks(p), _ap_gather_wood(p, 'Prepare mining'));
        return(true)
    );
    false
);

_ap_close_chest() -> (
    s = global_ap:'chest_screen';
    if(s != null && screen_property(s, 'open'),
        global_ap:'menu_busy' = true;
        close_screen(s);
        global_ap:'menu_busy' = false
    );
    global_ap:'chest_screen' = null
);

// Only chests in this dimension and near the current mine entrance count; others belong to an earlier base.
_ap_mine_chest(p) -> (
    mine = global_ap:'mine';
    if(mine == null, return(null));
    mine:'chests' = filter(mine:'chests', _:'dimension' != current_dimension() || !loaded(_:'pos') ||
        str(block(_:'pos')) == 'chest');
    entry = first(mine:'chests', !_:'full' && _:'dimension' == current_dimension() &&
        _ap_horizontal_distance(_:'pos', global_ap:'home') <= global_ap_search_radius ^ 2);
    if(entry == null, null, entry:'pos')
);

_ap_mine_chest_placed(p, cell) -> (
    mine = global_ap:'mine';
    if(mine == null || str(block(cell)) != 'chest', return());
    put(get(mine, 'chests'), null, {'pos' -> cell, 'full' -> false, 'dimension' -> current_dimension()});
    _ap_trace(p, 'mining_chest_placed', cell);
    _ap_save(p)
);

_ap_mine_chest_full(p, cell, why) -> (
    _ap_close_chest();
    mine = global_ap:'mine';
    if(mine == null, return());
    for(mine:'chests', if(_:'pos' == cell, put(_, 'full', true)));
    _ap_trace(p, 'mining_chest_full', {'pos' -> cell, 'reason' -> why});
    _ap_save(p)
);

// A reachable open cell for a chest: near the entrance and at its height, or once the player stands at the
// entrance with nothing suitable there, any open cell within a few blocks of the player.
_ap_mine_chest_spot(p, anywhere) -> (
    home = global_ap:'home';
    places = filter(keys(global_ap:'graph'), air(_) && _ap_walkable(_) && _ != _ap_cell(p) && _ != home &&
        if(anywhere, _ap_distance(_ap_center(_), pos(p)) <= 36,
            _ap_horizontal_distance(_, home) <= 64 && abs(_:1 - home:1) <= 4) &&
        !_ap_interactive(_ + [0, -1, 0]) && !_ap_contains(global_ap:'mining_route', _) &&
        !_ap_contains(global_ap:'tree':'roots', _) && _ap_clear(_ + [0, 1, 0]) &&
        _ap_stance(p, _ + [0.5, 0, 0.5], 4.2, _ + [0, -1, 0]) != null);
    first(sort_key(places, [if(_ap_mine_at_surface(_), 0, 1), _ap_distance(_ap_center(_), pos(p))]),
        _ap_spot_keeps_paths(_))
);

_ap_at_mine_home(p) -> (
    home = global_ap:'home';
    _ap_horizontal_distance(pos(p), home) <= 16 && abs(pos(p):1 - home:1) <= 2
);

// Goes back to the mine entrance first, then crafts a chest when none is carried and places it on open ground there.
// Heading for the entrance is also what gets the miner off a ledge or out of a pit below it.
_ap_mine_place_chest(p) -> (
    home = global_ap:'home';
    near = _ap_horizontal_distance(pos(p), home) <= 64 && abs(pos(p):1 - home:1) <= 4;
    target = if(near, _ap_mine_chest_spot(p, false), null);
    if(target == null && !_ap_at_mine_home(p),
        _ap_close_crafting();
        _ap_close_furnace();
        _ap_towards(p, home, 'the mine entrance');
        return(true)
    );
    if(target == null, target = _ap_mine_chest_spot(p, true));
    if(target == null,
        _ap_blocked('Blocked: no open spot for the spoils chest at the mine entrance');
        return(true)
    );
    if(_ap_count(p, 'chest') == 0,
        if(!_ap_craft_item(p, 'chest'), _ap_gather_wood(p, 'Prepare mining'));
        return(true)
    );
    _ap_close_crafting();
    _ap_close_furnace();
    _ap_use_block(p, target + [0, -1, 0], target, 'chest', 'chest',
        _ap_find(p, _(stack) -> stack != null && stack:0 == 'chest'));
    true
);

_ap_mine_deliver(p, mine) -> (
    s = global_ap:'chest_screen';
    if(s != null, _ap_mine_deposit(p, mine, s); return());
    if(length(_ap_mine_spoil_slots(p)) == 0, _ap_mine_delivered(p, mine, 0); return());
    chest = _ap_mine_chest(p);
    if(chest == null, _ap_mine_place_chest(p); return());
    // Walk over first: from a pit or a fresh survey elsewhere the chest may simply be out of the surveyed area.
    if(!loaded(chest) || _ap_stance(p, chest + [0.5, 0.5, 0.5], 4.2, null) == null,
        before = global_ap:'retry_at';
        _ap_towards(p, chest, 'the spoils chest');
        if(global_ap:'retry_at' > before,
            mine:'chest_tries' = if(mine:'chest_tries' == null, 1, mine:'chest_tries' + 1);
            if(mine:'chest_tries' >= 5, mine:'chest_tries' = 0; _ap_mine_chest_full(p, chest, 'no route to it'))
        );
        return()
    );
    mine:'chest_tries' = 0;
    _ap_use_block(p, chest, chest, 'chest', 'open_chest', null)
);

_ap_mine_deposit(p, mine, s) -> (
    _ap_mine_intent('storing spoils in the chest');
    _ap_require(screen_property(s, 'valid') && screen_property(s, 'cursor') == null, 'Chest menu is not usable.');
    stored = 0;
    left = 0;
    for(_ap_mine_spoil_slots(p),
        slot = _;
        before = inventory_get(p, slot):1;
        _ap_menu_action(s, 'quick_move', {'slot' -> _ap_slot(s, slot)});
        after = inventory_get(p, slot);
        remaining = if(after == null, 0, after:1);
        stored += before - remaining;
        left += remaining
    );
    chest = global_ap:'chest_pos';
    _ap_close_chest();
    _ap_trace(p, 'mining_spoils_stored', {'chest' -> chest, 'items' -> stored, 'left' -> left});
    if(left > 0, _ap_mine_chest_full(p, chest, 'full'); return());
    _ap_mine_delivered(p, mine, stored)
);

_ap_mine_delivered(p, mine, stored) -> (
    mine:'delivered' = tick_time();
    mine:'phase' = mine:'after';
    _ap_save(p)
);

_ap_mine_leave_reason(p, mine) -> (
    if(mine:'finished', return('finished'));
    // A full inventory only goes up when the chest can take something; supplies alone never fill it, and spare
    // stone or dirt is thrown away below instead.
    if(length(filter(_ap_inventory(p), _ == null)) <= 2 &&
        length(_ap_mine_spoil_slots(p)) > length(_ap_mine_junk_slots(p)), return('deliver'));
    if(_ap_meal_count(p) < 4, return('resupply'));
    if(_ap_count(p, 'torch') < 8 && !_ap_can_make_torches(p), return('resupply'));
    // A broken pickaxe is replaced below when stone or wood for one is carried; only without either does it go up.
    if(_ap_pick_rank(p) < 1 && _ap_replacement_pickaxe(p) == null, return('resupply'));
    // Valuables go up regularly, even before the inventory fills: every 20 minutes of play, not of real time,
    // so a paused game does not send the miner up as soon as it picks up the next ore.
    if(tick_time() - mine:'delivered' > 24000 &&
        first(_ap_inventory(p), _ != null && _:0 != 'coal' && _ap_contains(global_ap_ore_drops, _:0)) != null,
        return('deliver'));
    null
);

_ap_mine_leave(p, mine, reason) -> (
    _ap_abort(p);
    here = _ap_cell(p);
    route = global_ap:'mining_route';
    if(length(route) > 0 && route:(length(route) - 1) != here && _ap_walkable(here), put(route, null, here));
    mine:'reason' = reason;
    mine:'resume' = mine:'phase';
    mine:'after' = if(reason == 'finished', 'done', 'prepare');
    mine:'route' = if(reason == 'finished', [], copy(route));
    mine:'route_index' = 0;
    mine:'failures' = 0;
    mine:'route_left' = length(route);
    mine:'route_since' = time();
    mine:'phase' = 'ascend';
    _ap_trace(p, 'mining_leave', {'reason' -> reason, 'pos' -> here, 'route' -> length(route)});
    _ap_save(p)
);

_ap_mine_lost(p, mine, why) -> (
    mine:'lost' = true;
    global_ap:'mining_route' = [];
    global_ap:'retry_at' = 0;
    global_ap:'escape_tried' = {};
    _ap_trace(p, 'mining_lost', {'reason' -> why, 'pos' -> _ap_cell(p)});
    _ap_save(p)
);

_ap_mine_surfaced(p, mine) -> (
    mine:'lost' = false;
    mine:'failures' = 0;
    mine:'phase' = 'deliver';
    global_ap:'mining_route' = [];
    _ap_trace(p, 'mining_surfaced', {'reason' -> mine:'reason', 'pos' -> _ap_cell(p)});
    _ap_survey_start(p);
    _ap_save(p)
);

// Back up along the remembered staircase and trail; anything that breaks it switches to digging straight up.
_ap_mine_ascend(p, mine) -> (
    if(mine:'lost', _ap_mine_escape(p, mine); return());
    route = global_ap:'mining_route';
    n = length(route);
    if(n == 0,
        if(_ap_mine_at_surface(_ap_cell(p)), _ap_mine_surfaced(p, mine), _ap_mine_lost(p, mine, 'no route back'));
        return()
    );
    // A trail point that lost its floor (an explosion, falling gravel) is skipped while the one before still stands.
    while(n > 1 && loaded(route:(n - 1)) && !_ap_walkable(route:(n - 1)) && _ap_walkable(route:(n - 2)), 64,
        _ap_trace(p, 'route_point_skipped', route:(n - 1));
        delete(route, n - 1);
        n = n - 1
    );
    if(n != mine:'route_left', mine:'route_left' = n; mine:'failures' = 0; mine:'route_since' = time());
    here = _ap_cell(p);
    graph = global_ap:'graph';
    if(n > 1 && tick_time() >= global_ap:'shortcut_at' && (global_ap:'anchor' == here || has(graph, here)),
        global_ap:'shortcut_at' = tick_time() + 20;
        // Out in the open within walking reach of the chests: the rest of the trail would only wander.
        home = _ap_mine_home(p);
        if(home != null && loaded(home) && _ap_mine_at_surface(here) &&
            (stance = _ap_stance(p, home + [0.5, 0.5, 0.5], 4.2, null); stance != null) &&
            _ap_path(here, stance, graph) != null,
            _ap_trace(p, 'mining_route_shortened', {'surfaced_at' -> here, 'skipped' -> n});
            _ap_mine_surfaced(p, mine);
            return()
        );
        // An earlier trail point already within walking reach is headed for directly.
        i = first(slice(filter(range(n - 1), has(graph, route:_)), 0, 3), _ap_path(here, route:_, graph) != null);
        if(i != null,
            _ap_trace(p, 'mining_route_shortened', {'to' -> route:i, 'skipped' -> n - 1 - i});
            route = slice(route, 0, i + 1);
            global_ap:'mining_route' = route;
            n = i + 1;
            mine:'route_left' = n;
            mine:'failures' = 0;
            mine:'route_since' = time()
        )
    );
    // Busy without getting any closer (e.g. climbing back and forth around a broken step) also counts as lost.
    if(mine:'route_since' != null && time() - mine:'route_since' > 60000,
        _ap_mine_lost(p, mine, 'no progress along the route');
        return()
    );
    goal = route:(n - 1);
    if(_ap_distance(goal, pos(p)) > 576, _ap_mine_lost(p, mine, 'route out of reach'); return());
    if(!has(global_ap:'graph', goal) && global_ap:'anchor' != _ap_cell(p) && !_ap_at_waypoint(pos(p), goal, 0.18),
        _ap_survey_start(p);
        return()
    );
    before = global_ap:'retry_at';
    _ap_return_surface(p);
    if(global_ap:'retry_at' > before,
        mine:'failures' += 1;
        if(mine:'failures' >= 3, _ap_mine_lost(p, mine, 'route blocked'))
    )
);

_ap_mine_escape(p, mine) -> (
    here = _ap_cell(p);
    if(_ap_mine_at_surface(here), _ap_mine_surfaced(p, mine); return());
    _ap_mine_intent('lost underground; digging straight up to the surface');
    // Lost means the trail back is given up; left over, its cells would still protect the blocks under them and
    // forbid pillaring or getting down there.
    if(length(global_ap:'mining_route') > 0, global_ap:'mining_route' = []; _ap_save(p));
    if(!p ~ 'on_ground', return());
    if(_ap_pillar(p, 'escape'), return());
    if(_ap_dig_up(p), return());
    // A step sideways may get away from water, gravel or lava overhead.
    tried = global_ap:'escape_tried';
    put(tried, here, true);
    for(global_ap_directions,
        cell = here + _;
        if(!has(tried, cell) && _ap_safe_floor(cell + [0, -1, 0]) &&
            _ap_begin_terrain(p, [cell + [0, 1, 0], cell], cell, 'clear'), return())
    );
    // There is always another way up: cut a staircase up toward the entrance, as a player digs out of a cave;
    // get down off a pillar or ledge to try from the ground; or walk to surveyed ground not tried yet.
    home = global_ap:'home';
    if(_ap_carve_toward(p, [home:0 + 0.5, max(home:1, here:1 + 16), home:2 + 0.5]), return());
    if(_ap_get_down(p, null, true), return());
    others = filter(keys(global_ap:'graph'), _ != here && !has(tried, _) && _ap_walkable(_));
    if(length(others) > 0,
        goal = sort_key(others, _ap_distance(_, here)):0;
        put(tried, goal, true);
        if(_ap_travel(p, goal, 'Cave mining: looking for a way up from elsewhere'), return())
    );
    if(_ap_try_escape(p), return());
    _ap_blocked('Blocked: lost underground with no safe way up; waiting for a change')
);

_ap_mine_goto(p, cell) -> (
    if(has(global_ap:'graph', cell), return(_ap_navigate(p, cell)));
    here = _ap_cell(p);
    if(global_ap:'anchor' != here, _ap_survey_start(p); return(true));
    choices = filter(keys(global_ap:'graph'),
        _ap_walkable(_) && _ap_distance(_, cell) + 1 < _ap_distance(here, cell));
    // No surveyed ground gets closer: cut a way toward the cell before building footholds or dropping.
    if(length(choices) == 0, return(_ap_carve_toward(p, _ap_center(cell)) || _ap_expand_route(p, cell)));
    _ap_navigate(p, sort_key(choices, _ap_distance(_, cell)):0)
);

// Walks back down the route saved when leaving, re-recording it as the trail up.
_ap_mine_return(p, mine) -> (
    saved = mine:'route';
    k = mine:'route_index';
    if(k >= length(saved),
        mine:'phase' = mine:'resume';
        mine:'route' = [];
        _ap_trace(p, 'mining_resumed', {'phase' -> mine:'phase', 'pos' -> _ap_cell(p)});
        _ap_save(p);
        return()
    );
    // Further trail points already within walking reach are headed for directly. The spot left from joins the trail
    // up, so the way back stays walkable.
    here = _ap_cell(p);
    graph = global_ap:'graph';
    if(tick_time() >= global_ap:'shortcut_at' && (global_ap:'anchor' == here || has(graph, here)),
        global_ap:'shortcut_at' = tick_time() + 20;
        j = first(slice(filter(range(length(saved) - 1, k, -1), has(graph, saved:_)), 0, 3),
            _ap_path(here, saved:_, graph) != null);
        if(j != null,
            route = global_ap:'mining_route';
            if(_ap_walkable(here) && (length(route) == 0 || route:(length(route) - 1) != here), put(route, null, here));
            _ap_trace(p, 'mining_route_shortened', {'to' -> saved:j, 'skipped' -> j - k});
            k = j;
            mine:'route_index' = k;
            mine:'failures' = 0;
            mine:'route_since' = time()
        )
    );
    goal = saved:k;
    _ap_mine_intent('returning to the mining site (' + k + '/' + length(saved) + ')');
    if(_ap_at_waypoint(pos(p), goal, 0.18),
        route = global_ap:'mining_route';
        if(length(route) == 0 || route:(length(route) - 1) != goal, put(route, null, goal));
        mine:'route_index' = k + 1;
        mine:'failures' = 0;
        mine:'route_since' = time();
        return()
    );
    stalled = mine:'route_since' != null && time() - mine:'route_since' > 90000;
    if(!stalled && _ap_mine_goto(p, goal), return());
    mine:'failures' += 1;
    if(stalled || mine:'failures' >= 3,
        // The way down changed; dig a fresh way down from here instead.
        _ap_trace(p, 'mining_route_abandoned', {'goal' -> goal, 'index' -> k});
        mine:'route' = [];
        mine:'phase' = 'descend';
        _ap_save(p)
    ,
        _ap_blocked('Blocked: the way back down to the mining site is not reachable yet')
    )
);

// Breadcrumbs: the trail back up grows every few blocks walked below ground; walking back over it cuts the loop.
_ap_mine_breadcrumb(p) -> (
    if(!p ~ 'on_ground', return());
    here = _ap_cell(p);
    route = global_ap:'mining_route';
    n = length(route);
    if(n == 0 || _ap_distance(here, route:(n - 1)) < 16 || !_ap_walkable(here), return());
    // Only a short walk through the surveyed graph counts as rejoining the trail, not a nearby parallel passage.
    back = first(range(n - 1), crumb = route:_;
        _ap_distance(here, crumb) <= 4 && has(global_ap:'graph', crumb) &&
            (path = _ap_path(here, crumb, global_ap:'graph'); path != null && length(path) <= 4));
    if(back != null, global_ap:'mining_route' = slice(route, 0, back + 1), put(route, null, here))
);

// Follows a dug staircase down from start, as a player walking it would: each step one block down and one across
// (turns allowed), at most two level steps in a row (ahead or sideways), mostly one block wide. Forks, such as a short
// abandoned attempt beside the real staircase, are explored and the deepest end is kept. Returns null unless at
// least min_steps such steps lead down into covered ground.
_ap_trace_stair(start, limit, min_steps) -> (
    up = [0, 1, 0];
    // Per reached cell: [parent, heading, level steps in a row, steps down, narrow steps down].
    info = {start -> [null, null, 0, 0, 0]};
    stack = [start];
    best = null;
    while(length(stack) > 0 && length(info) < limit, limit,
        c = stack:(length(stack) - 1);
        delete(stack, length(stack) - 1);
        here = info:c;
        d = here:1;
        moves = [];
        if(d != null && here:2 < 2,
            for([d, _ap_turn(d), [0, 0, 0] - _ap_turn(d)],
                if(!has(info, c + _) && loaded(c + _) && _ap_walkable(c + _), put(moves, null, [c + _, _, false]))));
        for(global_ap_directions,
            h = _;
            n = c + h - up;
            if(!has(info, n) && loaded(n) && _ap_walk_clear(c + h + up) && _ap_walkable(n),
                put(moves, null, [n, h, true]))
        );
        // The straight continuation is pushed last, so it is followed first.
        for(sort_key(moves, if(_:1 == d && _:2, 1, 0)),
            n = _:0;
            h = _:1;
            if(_:2,
                s = _ap_turn(h);
                steps = here:3 + 1;
                narrow = here:4 + if(!_ap_walk_clear(n + s) && !_ap_walk_clear(n - s), 1, 0);
                // Open slopes and cave floors are wide; a staircase only has a few open sides near its mouth.
                if(steps - narrow > 3 + steps * 0.25, continue());
                put(info, n, [c, h, 0, steps, narrow]);
                if(best == null || n:1 < best:1 || (n:1 == best:1 && steps > info:best:3), best = n)
            ,
                put(info, n, [c, h, here:2 + 1, here:3, here:4])
            );
            put(stack, null, n)
        )
    );
    if(best == null, return(null));
    steps = info:best:3;
    if(steps < min_steps || info:best:4 < steps * 0.6 || _ap_open_sky(best), return(null));
    cells = [];
    c = best;
    while(c != null, limit + 1,
        put(cells, null, c);
        c = info:c:0
    );
    cells = map(range(length(cells) - 1, -1, -1), cells:_);
    // The bottom step's heading is where the staircase was going, and where a branch mine dug from it starts.
    {'cells' -> cells, 'bottom' -> best, 'direction' -> info:best:1, 'steps' -> steps}
);

// Survey: a staircase going down from where daylight still reaches is a mine entrance a player would notice.
// Each one is remembered with where its steps end, at most 16 per dimension.
_ap_note_mine_entrance(p, here, survey) -> (
    if(has(survey, 'stairs') && has(survey:'stairs', here), return());
    if(!loaded(here) || sky_light(here) == 0, return());
    up = [0, 1, 0];
    // Two straight steps down with headroom, checked before following the whole staircase.
    if(first(global_ap_directions,
        h = _;
        _ap_walk_clear(here + h) && _ap_walk_clear(here + h - up) && solid(here + h - up * 2) &&
            _ap_walk_clear(here + h * 2 - up) && _ap_walk_clear(here + h * 2 - up * 2) && solid(here + h * 2 - up * 3)
    ) == null, return());
    mines = global_ap:'navigation':'mines';
    if(first(mines, _ap_distance(_:'pos', here) <= 9) != null, return());
    trace = _ap_trace_stair(here, 400, 10);
    if(trace == null, return());
    _ap_remember_stair(trace);
    if(!has(survey, 'stairs'), put(survey, 'stairs', {}));
    for(trace:'cells', put(get(survey, 'stairs'), _, true));
    site = {'pos' -> here, 'bottom' -> trace:'bottom', 'direction' -> trace:'direction', 'steps' -> trace:'steps'};
    // The same staircase seen from a lower step keeps the entry that starts highest.
    same = first(mines, _ap_distance(_:'bottom', trace:'bottom') <= 16);
    if(same != null,
        if(same:'steps' >= trace:'steps', return());
        mines = filter(mines, _ != same)
    );
    put(mines, null, site);
    if(length(mines) > 16, mines = slice(sort_key(mines, _ap_horizontal_distance(_:'pos', global_ap:'home')), 0, 16));
    put(get(global_ap, 'navigation'), 'mines', mines);
    _ap_trace(p, 'mine_entrance_found', site);
    _ap_save(p)
);

// Walks down a staircase instead of digging one: the remembered route is followed like a way back to the
// mining site, and the descent continues from its bottom in the direction of its last step.
_ap_mine_take_stair(p, mine, trace, from_surface) -> (
    _ap_remember_stair(trace);
    mine:'route' = trace:'cells';
    mine:'route_index' = 0;
    mine:'route_since' = time();
    mine:'failures' = 0;
    mine:'resume' = 'descend';
    mine:'phase' = 'return';
    mine:'stair_follow' = true;
    global_ap:'mining_direction' = trace:'direction';
    route = global_ap:'mining_route';
    if(from_surface && length(route) > 1, global_ap:'mining_route' = slice(route, 0, 1));
    _ap_trace(p, 'mine_stair_taken', {'entrance' -> trace:'cells':0, 'bottom' -> trace:'bottom', 'steps' -> trace:'steps'});
    _ap_save(p);
    true
);

// Branch mining takes a staircase the surveys found before digging its own: one that reaches the branch level
// first, then the nearest that ends well below the miner. Its bottom becomes the branch origin and its last step
// the base direction, so an earlier branch mine dug from there continues with the same layout.
_ap_mine_known_stair(p, mine) -> (
    if(mine:'style' != 'branch', return(false));
    here = _ap_cell(p);
    // Arriving at the end of a staircase that went on beyond what was loaded when it was traced.
    if(mine:'stair_follow',
        mine:'stair_follow' = false;
        more = _ap_trace_stair(here, 400, 4);
        if(more != null && more:'bottom':1 <= here:1 - 4, return(_ap_mine_take_stair(p, mine, more, false)))
    );
    tried = if(type(mine:'stairs_tried') == 'list', mine:'stairs_tried', []);
    level = _ap_branch_level();
    sites = filter(global_ap:'navigation':'mines', _:'bottom':1 <= here:1 - 8 && !_ap_contains(tried, _:'pos') &&
        _ap_horizontal_distance(_:'pos', global_ap:'home') <= _ap_search_limit() ^ 2);
    if(length(sites) == 0, return(false));
    site = sort_key(sites, [if(_:'bottom':1 <= level + 1, 0, 1), _:'bottom':1, _ap_distance(_:'pos', here)]):0;
    mine:'stairs_tried' = [... tried, site:'pos'];
    trace = if(loaded(site:'pos'), _ap_trace_stair(site:'pos', 400, 10), null);
    if(trace == null || trace:'bottom':1 > here:1 - 8,
        put(get(global_ap, 'navigation'), 'mines', filter(global_ap:'navigation':'mines', _:'pos' != site:'pos'));
        _ap_trace(p, 'mine_entrance_gone', site);
        return(false)
    );
    _ap_mine_take_stair(p, mine, trace, true)
);

_ap_tunnel_safe(cell) -> _ap_excavatable(cell) && !_ap_protected_support(cell) && _ap_dig_area_safe(cell);

// Main tunnels start 30 blocks long; an existing mine found already complete is lengthened by 30 each time.
_ap_branch_length(t) -> if(t != null && type(t:'length') == 'number', t:'length', global_ap_branch_length);

// A cell of the planned branch mine: main tunnels in three directions from the origin, side tunnels every third block.
_ap_tunnel_cell(cell) -> (
    t = if(global_ap:'mine' != null, global_ap:'mine':'tunnel', null);
    if(t == null || t:'origin' == null, return(false));
    rel = cell - t:'origin';
    if(rel:1 != 0 && rel:1 != 1, return(false));
    span = _ap_branch_length(t);
    first([t:'base', _ap_turn(t:'base'), [0, 0, 0] - _ap_turn(t:'base')],
        d = _;
        s = _ap_turn(d);
        along = rel:0 * d:0 + rel:2 * d:2;
        across = rel:0 * s:0 + rel:2 * s:2;
        along >= 0 && along <= span &&
            (across == 0 || (along > 0 && along % 3 == 0 && abs(across) <= global_ap_branch_side))
    ) != null
);

// A tunnel cell that is already dug and closed: two blocks high under a solid ceiling, on a solid floor, with no
// opening beside it (or ahead, at a tunnel end). Such cells are passed without walking each one again.
_ap_tunnel_dug(cell, d, last) -> (
    s = _ap_turn(d);
    up = [0, 1, 0];
    _ap_walkable(cell) && !_ap_walk_clear(cell + up * 2) &&
        all([cell + s, cell - s, cell + up + s, cell + up - s, ... if(last, [cell + d, cell + d + up], [])],
            !_ap_mine_opening(_))
);

// Open air next to a dug passage that is not part of it: a cave, ravine, crack or mineshaft to close off.
// Skylight only marks the entrance near the surface, where the staircase is meant to be open.
_ap_mine_opening(cell) -> loaded(cell) && _ap_clear(cell) &&
    (sky_light(cell) == 0 || cell:1 < global_ap:'home':1 - 12) &&
    !has(global_ap:'unsealable', cell) && !has(global_ap:'vein', cell) && !_ap_tunnel_cell(cell) &&
    first([cell, cell + [0, -1, 0], cell + [0, -2, 0]],
        has(global_ap:'excavated', _) || has(global_ap:'stair_cells', _)) == null &&
    first(global_ap:'mining_route', cell == _ || cell == _ + [0, 1, 0] || cell == _ + [0, 2, 0]) == null;

// Steps of staircases found by tracing belong to a mine, not a cave, so they are never sealed off.
_ap_remember_stair(trace) -> (
    cells = global_ap:'stair_cells';
    for(trace:'cells', if(length(cells) < 4096, put(cells, _, true)))
);

// Once per activation, the remembered entrances in reach are traced again, so their steps are known as dug.
_ap_trace_known_stairs() -> (
    global_ap:'stairs_traced' = true;
    for(global_ap:'navigation':'mines',
        if(loaded(_:'pos'),
            trace = _ap_trace_stair(_:'pos', 400, 4);
            if(trace != null, _ap_remember_stair(trace))
        )
    )
);

// Space the miner dug itself: tunnels, staircase, route, and the holes and passages left by following ore veins.
_ap_mine_dug(cell) -> _ap_tunnel_cell(cell) || has(global_ap:'vein', cell) ||
    first([cell, cell + [0, -1, 0], cell + [0, -2, 0]], has(global_ap:'excavated', _)) != null ||
    first(global_ap:'mining_route', cell == _ || cell == _ + [0, 1, 0] || cell == _ + [0, 2, 0]) != null;

_ap_mine_vein_add(cell) -> (
    if(has(global_ap:'vein', cell), return());
    put(get(global_ap, 'vein'), cell, true);
    mine = global_ap:'mine';
    if(mine == null, return());
    // Mines started before vein memory existed get their list on first use.
    if(type(mine:'vein') != 'list', put(get(global_ap, 'mine'), 'vein', []));
    if(length(global_ap:'mine':'vein') < 512, put(get(global_ap, 'mine', 'vein'), null, cell))
);

// Open cells joined to start that the mine does not already own, or null past the limit (a real cave).
_ap_mine_pocket(start, limit) -> (
    pocket = {start -> true};
    queue = [start];
    index = 0;
    while(index < length(queue), limit + 1,
        cell = queue:index;
        index += 1;
        for([... global_ap_directions, [0, 1, 0], [0, -1, 0]],
            side = cell + _;
            if(!has(pocket, side) && _ap_mine_opening(side),
                if(length(pocket) >= limit, return(null));
                put(pocket, side, true);
                put(queue, null, side))
        )
    );
    pocket
);

// An ore whose open face belongs to the mine rather than to a cave.
_ap_mine_dug_exposed(cell) -> first([... global_ap_directions, [0, 1, 0], [0, -1, 0]],
    side = cell + _;
    loaded(side) && _ap_clear(side) && _ap_mine_dug(side)) != null;

// Digging these cells must not break into a cave: every open neighbour has to be the miner's own space.
_ap_mine_dig_closed(cells) -> all(cells,
    cell = _;
    all([... global_ap_directions, [0, 1, 0], [0, -1, 0]],
        side = cell + _;
        _ap_contains(cells, side) || !_ap_mine_opening(side)));

// A vein block the tunnel alone cannot reach: dig the stone between a mined ore and a diagonal one, or a
// standing spot inside the ore hole so the rest of the vein comes within reach.
_ap_mine_vein_step(p, rank) -> (
    vein = global_ap:'vein';
    if(length(vein) == 0, return(false));
    up = [0, 1, 0];
    sides = [... global_ap_directions, up, [0, -1, 0]];
    here = pos(p);
    nodes = filter(keys(global_ap:'graph'), _ap_walkable(_));
    if(length(nodes) == 0, return(false));
    ores = filter(global_ap:'ores', loaded(_) && has(global_ap_ores, str(block(_))) &&
        (level = _ap_dig_level(_); level != null && level <= rank) &&
        _ap_box_distance(here, _, _ + [1, 1, 1]) <= 256);
    // Stone around a vein, or an ore the carried pickaxe can harvest.
    diggable = (_(cell, outer(rank)) -> _ap_clear(cell) || (_ap_tunnel_safe(cell) &&
        (!has(global_ap_ores, str(block(cell))) || (level = _ap_dig_level(cell); level != null && level <= rank))));
    for(sort_key(ores, _ap_distance(_, here)),
        ore = _;
        holes = filter(map(rect(ore, 1, 1, 1), pos(_)), has(vein, _) && _ap_clear(_));
        if(length(holes) == 0, continue());
        exposed = _ap_exposed(ore);
        for(holes,
            hole = _;
            if(!exposed,
                for(sides,
                    connector = ore + _;
                    key = ['expose', connector];
                    if(has(global_ap:'vein_tried', key) || reduce(connector - hole, _a + abs(_), 0) != 1 ||
                        _ap_clear(connector) || !call(diggable, connector) ||
                        !_ap_mine_dig_closed([connector]), continue());
                    stance = first(nodes,
                        _ap_box_distance(_ap_center(_) + [0, p ~ 'eye_height', 0], connector, connector + [1, 1, 1]) <= 20.25 &&
                        _ != connector + up);
                    if(stance == null, continue());
                    put(get(global_ap, 'vein_tried'), key, true);
                    if(!_ap_begin_terrain(p, [connector], null, 'clear'), continue());
                    if(stance != _ap_cell(p), put(get(global_ap, 'terrain'), 'approach', stance));
                    _ap_mine_vein_add(connector);
                    _ap_mine_intent('following an ore vein');
                    _ap_trace(p, 'vein_expose', {'ore' -> ore, 'connector' -> connector});
                    return(true)
                )
            ,
                for([hole, hole - up],
                    feet = _;
                    cells = [feet, feet + up];
                    key = ['enter', feet];
                    if(has(global_ap:'vein_tried', key) || has(global_ap:'graph', feet) ||
                        _ap_box_distance(_ap_center(feet) + [0, p ~ 'eye_height', 0], ore, ore + [1, 1, 1]) > 20.25 ||
                        !_ap_safe_floor(feet - up) || !all(cells, call(diggable, _)) ||
                        !_ap_mine_dig_closed(filter(cells, !_ap_clear(_))), continue());
                    stance = first(sort_key(filter(nodes,
                        abs(_:1 - feet:1) <= 1 && _ap_horizontal_distance(_, feet) == 1), abs(_:1 - feet:1)), true);
                    if(stance == null, continue());
                    put(get(global_ap, 'vein_tried'), key, true);
                    if(!_ap_begin_terrain(p, filter(cells, !_ap_clear(_)), feet, 'clear'), continue());
                    if(stance != _ap_cell(p), put(get(global_ap, 'terrain'), 'approach', stance));
                    for(cells, _ap_mine_vein_add(_));
                    _ap_mine_intent('stepping into an ore vein');
                    _ap_trace(p, 'vein_enter', {'ore' -> ore, 'stand' -> feet});
                    return(true)
                )
            )
        )
    );
    false
);

// Places a building block into an open cell against any visible neighbouring face.
_ap_seal(p, cell) -> (
    slot = _ap_building_slot(p);
    here = _ap_cell(p);
    // Without blocks the opening is remembered and closed once digging has produced some.
    if(slot == null,
        if(!_ap_contains(global_ap:'reseal', cell) && length(global_ap:'reseal') < 64,
            put(get(global_ap, 'reseal'), null, cell));
        return(false)
    );
    if(cell == here || cell == here + [0, 1, 0] || !p ~ 'on_ground', return(false));
    if(_ap_clear_of(p, cell), return(true));
    eye = pos(p) + [0, p ~ 'eye_height', 0];
    for([... global_ap_build_faces, ['down', [0, -1, 0]]],
        face = _:0;
        offset = _:1;
        support = cell - offset;
        key = [cell, face];
        if(has(global_ap:'seal_blocked', key) || !_ap_build_support(support), continue());
        point = support + [0.5, 0.5, 0.5] + offset * 0.49;
        plane = support + [0.5, 0.5, 0.5] + offset * 0.5;
        if(reduce((eye - plane) * offset, _a + _, 0) <= 0.02 || _ap_distance(eye, point) > 17.64, continue());
        _ap_halt(p);
        item = _ap_inventory(p):slot:0;
        _ap_mine_intent('closing an opening with ' + item);
        if(!_ap_aim(p, point), return(true));
        hit = query(p, 'trace', 4.5, 'blocks', 'exact');
        if(!_ap_trace_block(p, support) || hit == null || abs(reduce((hit - plane) * offset, _a + _, 0)) > 0.01,
            put(get(global_ap, 'seal_blocked'), key, true);
            return(true)
        );
        _ap_equip(p, slot);
        global_ap:'operation' = {'kind' -> 'seal', 'target' -> support, 'face' -> face, 'result' -> cell,
            'expected' -> item, 'since' -> time(), 'dimension' -> p ~ 'dimension'};
        _ap_command(p, 'use once');
        return(true)
    );
    put(get(global_ap, 'unsealable'), cell, true);
    _ap_trace(p, 'seal_unavailable', cell);
    false
);

_ap_mine_seal_stair(p, here, d) -> (
    s = _ap_turn(d);
    up = [0, 1, 0];
    for([here + s, here - s, here + up + s, here + up - s, here + up * 2 + s, here + up * 2 - s, here + up * 3],
        if(_ap_mine_opening(_) && _ap_seal(p, _), return(true))
    );
    false
);

_ap_mine_seal_tunnel(p, cell, d, last) -> (
    s = _ap_turn(d);
    up = [0, 1, 0];
    candidates = [cell + s, cell - s, cell + up + s, cell + up - s, cell + up * 2];
    if(last, candidates = [... candidates, cell + d, cell + d + up]);
    for(candidates, if(_ap_mine_opening(_) && _ap_seal(p, _), return(true)));
    false
);

_ap_mine_reseal(p) -> (
    global_ap:'reseal' = filter(global_ap:'reseal', _ap_clear(_) && !has(global_ap:'unsealable', _));
    if(_ap_building_slot(p) == null, return(false));
    // Openings recorded elsewhere wait until the miner passes within reach again.
    eye = pos(p) + [0, p ~ 'eye_height', 0];
    cell = first(global_ap:'reseal', _ap_box_distance(eye, _, _ + [1, 1, 1]) <= 17.64);
    cell != null && _ap_seal(p, cell)
);

// Exposed ores from coal to diamond that a carried pickaxe can harvest, including a worn one set aside for
// precious ores; caving goes for armor metal first.
_ap_mine_ores(p, mine) -> (
    if(global_ap:'mining_target' != null && _ap_continue_mining(p), return(true));
    rank = _ap_harvest_rank(p);
    armor = mine:'style' == 'caving' && _ap_armor_wanted(p);
    here = pos(p);
    eye = here + [0, p ~ 'eye_height', 0];
    branch = mine:'style' == 'branch';
    targets = filter(global_ap:'ores', loaded(_) && has(global_ap_ores, str(block(_))) &&
        !has(global_ap:'mining_rejected', _) && _ap_exposed(_) &&
        (level = _ap_dig_level(_); level != null && level <= rank) &&
        // Branch mining takes what its own tunnels and vein holes expose instead of wandering into caves.
        (!branch || _ap_mine_dug_exposed(_)) &&
        // An ore that repeatedly had no usable view is not returned to.
        if(has(global_ap:'ore_failures', _), global_ap:'ore_failures':_, 0) < 3 &&
        _ap_safe_dig(p, _, false));
    if(length(targets) == 0, return(_ap_mine_vein_step(p, rank)));
    best = sort_key(targets,
        resource = global_ap_ores:(str(block(_))):0;
        [if(armor && _ap_contains(['iron', 'copper'], resource), 0, 1), _ap_distance(_, here)]):0;
    global_ap:'mining_target' = {'pos' -> best, 'block' -> str(block(best)),
        'resource' -> global_ap_ores:(str(block(best))):0, 'purpose' -> 'ore'};
    _ap_trace(p, 'ore_selected', global_ap:'mining_target');
    _ap_continue_mining(p) || length(global_ap:'path') > 0
);

_ap_mine_ore_done(p, op) -> (
    target = op:'target';
    global_ap:'mining_target' = null;
    _ap_trace(p, 'ore_mined', {'pos' -> target, 'block' -> op:'expected'});
    _ap_mine_vein_add(target);
    sides = [... global_ap_directions, [0, 1, 0], [0, -1, 0]];
    // Veins also connect along edges and corners; those ores are uncovered by the vein step.
    for(rect(target, 1, 1, 1),
        cell = pos(_);
        if(loaded(cell) && has(global_ap_ores, str(_)) && !_ap_contains(global_ap:'ores', cell),
            put(get(global_ap, 'ores'), null, cell))
    );
    // Branch tunnels stay closed and walkable: a floor ore hole, or an ore hole that broke through into a
    // cave, is filled again once the exposed ores around it are mined.
    if(global_ap:'focus' == 'branch' && ((!_ap_tunnel_cell(target) && _ap_tunnel_cell(target + [0, 1, 0])) ||
        first(sides, _ap_mine_opening(target + _)) != null),
        put(get(global_ap, 'reseal'), null, target));
    // A floor ore leaves a hole under a cell the survey still treats as walkable.
    if(has(global_ap:'graph', target + [0, 1, 0]), _ap_survey_start(p))
);

_ap_collect_spoils(p) -> (
    blocks = reduce(_ap_inventory(p), _a + if(_ap_building_stack(_) && !item_tags(_:0, 'planks'), _:1, 0), 0);
    _ap_collect_items(p, filter(entity_area('item', p, [8, 4, 8]),
        stack = query(_, 'item');
        _ap_contains(global_ap_ore_drops, stack:0) ||
            (_ap_material_item(stack) && (!_ap_building_stack(stack) || blocks < global_ap_mine_blocks))),
        if(global_ap:'focus' == 'branch', 'Branch mining', 'Cave mining'), true) || _ap_mine_fetch_drop(p)
);

// Ore drops that fell into a mined-out pit deeper than one step: dig a short column beside them and drop in
// through a checked descent. Climbing back out builds a step or pillar with the carried stone.
_ap_mine_fetch_drop(p) -> (
    if(!p ~ 'on_ground' || global_ap:'terrain' != null, return(false));
    here = _ap_cell(p);
    graph = global_ap:'graph';
    up = [0, 1, 0];
    drops = filter(entity_area('item', p, [8, 5, 8]), _ ~ 'on_ground' &&
        _ap_contains(global_ap_ore_drops, query(_, 'item'):0) && !has(global_ap:'vein_tried', ['drop', _ ~ 'id']));
    for(sort_key(drops, _ap_distance(pos(_), pos(p))),
        item = _;
        put(get(global_ap, 'vein_tried'), ['drop', item ~ 'id'], true);
        drop = pos(item);
        cell = map(drop, floor(_));
        landings = filter([cell, ... map(global_ap_directions, cell + _)],
            abs(_:0 + 0.5 - drop:0) < 1.3 && abs(_:2 + 0.5 - drop:2) < 1.3 && !has(graph, _));
        for(landings,
            landing = _;
            for(global_ap_directions,
                side = landing + _;
                for([1, 2, 3, 4],
                    base = side + up * _;
                    if(!has(graph, base) || !_ap_walkable(base), continue());
                    plan = _ap_descent_plan(p, base, landing, false);
                    if(plan == null, continue());
                    dug = filter(plan:'cells', !_ap_clear(_));
                    // The pit holding the drop must be a small enclosed pocket, such as a mined-out vein, not a cave.
                    pocket = {};
                    if(global_ap:'focus' == 'branch',
                        pocket = _ap_mine_pocket(landing, 48);
                        if(pocket == null || !all(dug,
                            cell = _;
                            all([... global_ap_directions, up, [0, -1, 0]],
                                side = cell + _;
                                _ap_contains(plan:'cells', side) || has(pocket, side) || !_ap_mine_opening(side))),
                            continue())
                    );
                    if(base != here && _ap_path(here, base, graph) == null, continue());
                    plan:'purpose' = 'return';
                    _ap_abort(p);
                    _ap_close_crafting();
                    _ap_close_furnace();
                    global_ap:'recovering' = false;
                    if(base != here, plan:'approach' = base);
                    global_ap:'terrain' = plan;
                    // The shaft belongs to the mine, so it is not sealed as a cave opening while the miner is below.
                    for([... plan:'cells', ... keys(pocket)], _ap_mine_vein_add(_));
                    _ap_mine_intent('dropping down to pick up ' + query(item, 'item'):0);
                    _ap_trace(p, 'drop_fetch', {'item' -> query(item, 'item'):0, 'base' -> base, 'landing' -> landing});
                    return(true)
                )
            )
        )
    );
    false
);

// Tool and armor upgrades the carried metal could pay for, best material first: [item, material, ingots needed].
_ap_mine_upgrades(p) -> (
    result = if(_ap_has_shield(p), [], [['shield', 'iron', 1]]);
    for(['iron', 'copper'],
        material = _;
        rank = global_ap_tools:material:0;
        for(global_ap_equipment,
            if(_ap_tool_rank(p, _) < rank, put(result, null, [material + '_' + _, material, if(_ == 'sword', 2, 3)])));
        for(['chestplate', 'leggings', 'helmet', 'boots'],
            kind = _;
            best = max(_ap_equipped_armor_score(p, kind), max(map(_ap_inventory(p), _ap_armor_score(_, kind))));
            if(best < rank, put(result, null, [material + '_' + kind, material, global_ap_armor:kind:1]))
        )
    );
    result
);

// Underground crafting: a pickaxe when the old one broke, then copper or iron tools and armor from mined metal.
_ap_mine_craft_wanted(p, mine) -> (
    rank = _ap_pick_rank(p);
    // A wooden stopgap pickaxe gives way to stone as soon as it has dug three.
    if(rank < 2 && rank >= 1 && _ap_resource_count(p, 'stone') >= 3, return('stone_pickaxe'));
    if(rank < 1, return(_ap_replacement_pickaxe(p)));
    upgrade = first(_ap_mine_upgrades(p), _ap_count(p, _:1 + '_ingot') >= _:2);
    if(upgrade == null, null, upgrade:0)
);

// The pickaxe to make when none is usable, from what is carried, best first: iron or copper from three ingots,
// stone from three stone, otherwise wood, which then digs the stone for a better one, as a player would rather than
// digging by hand. Sticks and a crafting table come from carried planks or logs unless already carried or placed
// nearby. Null when none can be made.
_ap_replacement_pickaxe(p) -> (
    wood = reduce(_ap_inventory(p), stack = _; _a + if(stack == null, 0, item_tags(stack:0, 'planks'), stack:1,
        first(global_ap_species, stack:0 == _ + '_log') != null, 4 * stack:1, 0), 0);
    table = global_ap:'table_owned' || _ap_count(p, 'crafting_table') > 0 || _ap_nearby_station('crafting_table') != null;
    need = if(_ap_count(p, 'stick') >= 2, 0, 2) + if(table, 0, 4);
    if(wood < need, return(null));
    metal = first(['iron', 'copper'], _ap_count(p, _ + '_ingot') >= 3);
    if(metal != null, return(metal + '_pickaxe'));
    if(_ap_resource_count(p, 'stone') >= 3, return('stone_pickaxe'));
    if(wood >= need + 3, 'wooden_pickaxe', null)
);

// A broken pickaxe is replaced on the spot in every phase: below ground, on the way up and to the chest, and back
// down, so nothing is dug by hand (stone dug by hand drops nothing). A crafting table placed for it is taken along
// again.
_ap_mine_pickaxe(p, mine) -> (
    // Finishing one: craft it (and any upgrade due) at the table, then take a placed table along again.
    if(global_ap:'pickaxe_craft',
        if(!global_ap:'table_owned' && global_ap:'craft_screen' == null && _ap_pick_rank(p) >= 1,
            global_ap:'pickaxe_craft' = false;
            return(false)
        );
        busy = _ap_craft_item(p, _ap_mine_craft_wanted(p, mine));
        if(!busy, global_ap:'pickaxe_craft' = false);
        return(busy)
    );
    if(_ap_pick_rank(p) >= 1, return(false));
    item = _ap_replacement_pickaxe(p);
    if(item == null, return(false));
    _ap_trace(p, 'pickaxe_replacing', {'item' -> item, 'phase' -> mine:'phase'});
    busy = _ap_craft_item(p, item);
    global_ap:'pickaxe_craft' = busy;
    busy
);

// Smelt once there is enough raw metal for the next upgrade, so a furnace is not set up for every ore.
_ap_mine_smelt_wanted(p, mine) -> (
    if(_ap_fuel_slot(p) == null, return(false));
    first(_ap_mine_upgrades(p),
        ingots = _ap_count(p, _:1 + '_ingot');
        ingots < _:2 && _ap_count(p, 'raw_' + _:1) > 0 && _ap_count(p, 'raw_' + _:1) + ingots >= _:2) != null
);

// Finish with a crafting table or furnace placed below ground and take it along again.
_ap_mine_stations(p, mine) -> (
    if(global_ap:'table_owned' || global_ap:'craft_screen' != null,
        return(_ap_craft_item(p, _ap_mine_craft_wanted(p, mine))));
    if(global_ap:'furnace_owned' || global_ap:'furnace_screen' != null,
        if(global_ap:'need_fuel' && global_ap:'furnace_owned' && _ap_fuel_slot(p) == null,
            _ap_close_furnace();
            global_ap:'need_fuel' = false;
            _ap_recover_station(p, 'furnace');
            return(true)
        );
        return(_ap_smelt_tick(p))
    );
    false
);

_ap_mine_upkeep(p, mine) -> (
    if(_ap_collect_spoils(p), return(true));
    if(_ap_count(p, 'torch') < global_ap_mine_torches && _ap_can_make_torches(p) && _ap_make_torches(p), return(true));
    item = _ap_mine_craft_wanted(p, mine);
    if(item != null && _ap_craft_item(p, item), return(true));
    if(_ap_mine_smelt_wanted(p, mine),
        if(_ap_count(p, 'furnace') == 0 && !global_ap:'furnace_owned',
            if(_ap_resource_count(p, 'stone') >= 8 && _ap_craft_item(p, 'furnace'), return(true))
        , _ap_smelt_tick(p),
            return(true)
        )
    );
    false
);

// One staircase step down. Branch mining bridges an opening under the next step instead of dropping into it.
_ap_mine_stair(p, mine) -> (
    here = _ap_cell(p);
    if(!p ~ 'on_ground' || here:1 <= system_info('world_bottom') + 6, return(false));
    current = global_ap:'mining_direction';
    up = [0, 1, 0];
    for([current, ... filter(global_ap_directions, _ != current)],
        d = _;
        next = here + d - up;
        upper = [here + d + up, here + d];
        floor = next - up;
        if(has(global_ap:'excavated', next) ||
            (mine:'style' == 'caving' && _ap_horizontal_distance(next, global_ap:'home') > global_ap_cave_radius ^ 2) ||
            !all(upper, _ap_clear(_) || _ap_safe_dig(p, _, false)), continue());
        if(_ap_safe_floor(floor),
            if(_ap_begin_terrain(p, [... upper, next], next, 'down'),
                global_ap:'mining_direction' = d;
                return(true)
            );
            continue()
        );
        if(mine:'style' != 'branch' || !_ap_clear(floor) || has(global_ap:'unsealable', floor) ||
            !(_ap_clear(next) || (_ap_tunnel_safe(next) && !_ap_ore_kept(p, next))), continue());
        global_ap:'mining_direction' = d;
        uncleared = filter(upper, !_ap_clear(_));
        if(length(uncleared) > 0,
            if(_ap_begin_terrain(p, uncleared, null, 'clear'), return(true));
            continue()
        );
        if(!_ap_clear(next),
            if(_ap_break(p, next, 'tunnel') || length(global_ap:'path') > 0, return(true));
            continue()
        );
        if(_ap_seal(p, floor), return(true))
    );
    false
);

// One level step of a two-high passage when no step down is safe: straight ahead first, then to either side,
// never back. Up to 24 such steps are taken before the staircase counts as blocked.
_ap_mine_detour(p, mine) -> (
    here = _ap_cell(p);
    if(!p ~ 'on_ground', return(false));
    taken = if(type(mine:'detour') == 'number', mine:'detour', 0);
    if(taken >= 24, return(false));
    up = [0, 1, 0];
    current = global_ap:'mining_direction';
    for([current, _ap_turn(current), [0, 0, 0] - _ap_turn(current)],
        d = _;
        next = here + d;
        cells = [next + up, next];
        if(has(global_ap:'excavated', next) || !_ap_safe_floor(next - up) ||
            !all(cells, _ap_clear(_) || (_ap_safe_dig(p, _, false) && !_ap_ore_kept(p, _))) ||
            !_ap_begin_terrain(p, filter(cells, !_ap_clear(_)), next, 'clear'), continue());
        global_ap:'mining_direction' = d;
        mine:'detour' = taken + 1;
        // The passage belongs to the staircase, so it is neither sealed as an opening nor dug back into.
        put(get(global_ap, 'excavated'), next, true);
        _ap_mine_intent('tunnelling around unsafe ground below (' + (taken + 1) + '/24)');
        _ap_trace(p, 'stair_detour', {'from' -> here, 'to' -> next});
        return(true)
    );
    false
);

// A cave, ravine or sinkhole already open nearby is quicker than a staircase: walk down into it as far as the
// ground allows. Only ground well below both the player and the entrance counts, so a gentle surface slope is not
// mistaken for a way down. Drops are left out: a way into the mine has to be walkable back up.
_ap_mine_into_cave(p, mine) -> (
    here = _ap_cell(p);
    home = global_ap:'home';
    lows = filter(keys(global_ap:'graph'), _:1 <= here:1 - 3 && _:1 <= home:1 - 4 && _ap_walkable(_) &&
        _ap_horizontal_distance(_, home) <= global_ap_cave_radius ^ 2 && !_ap_zone_explored(_));
    if(length(lows) == 0, return(false));
    goal = sort_key(lows, [_:1, _ap_distance(_ap_center(_), pos(p))]):0;
    if(!_ap_travel(p, goal, 'Cave mining: walking down into the cave'), return(false));
    _ap_trace(p, 'cave_walk_down', {'from' -> here, 'to' -> goal});
    true
);

// An open space under a column worth exploring: the floor of an open pit, sinkhole or ravine that lies well below
// the ground around it, or the topmost enclosed space below the surface, dark or reached by daylight. It needs a
// standing cell with headroom and a solid floor, with air on most sides at both levels, so a crack or the miner's
// own one-block tunnel does not count.
_ap_cave_pocket(column) -> (
    if(!loaded(column), return(null));
    up = [0, 1, 0];
    roomy = (_(cell) -> reduce([[1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [1, 0, 1], [1, 0, -1], [-1, 0, 1], [-1, 0, -1]],
        _a + (if(air(cell + _), 1, 0) + if(air(cell + _ + [0, 1, 0]), 1, 0)), 0) >= 10);
    floor_y = top('terrain', column);
    open = [column:0, floor_y, column:2];
    around = map([[4, 0, 0], [-4, 0, 0], [0, 0, 4], [0, 0, -4]], if(loaded(column + _), top('terrain', column + _), floor_y));
    if(reduce(around, _a + _, 0) / 4 - floor_y >= 6 && air(open) && air(open + up) && _ap_safe_floor(open - up) &&
        !_ap_mine_dug(open) && !_ap_zone_explored(open) && call(roomy, open),
        return(open));
    y = floor_y - 5;
    bottom = _ap_cave_floor();
    while(y > bottom, 400,
        cell = [column:0, y, column:2];
        y += -2;
        if(!air(cell), continue());
        // Settle onto the floor of this open space.
        while(air(cell - up) && cell:1 > bottom, 8, cell = cell - up);
        // Spaces in areas already explored are passed over for ones further down the column.
        if(!air(cell + up) || !_ap_safe_floor(cell - up) || _ap_mine_dug(cell) || has(global_ap:'stair_cells', cell) ||
            _ap_zone_explored(cell), continue());
        if(call(roomy, cell), return(cell))
    );
    null
);

// Underground caves within 32 blocks, as a player would hear and dig toward them: columns every six blocks are probed
// downward from just under the surface, a dozen per tick. The result is reused until the miner moves 16 blocks away
// or five minutes pass. Returns true while still probing.
_ap_cave_scan_step(p) -> (
    here = _ap_cell(p);
    scan = global_ap:'cave_scan';
    if(scan == null || (scan:'done' && (_ap_horizontal_distance(scan:'center', here) > 256 ||
        tick_time() - scan:'tick' > 6000 || scan:'dimension' != p ~ 'dimension')),
        columns = [];
        for(range(-30, 31, 6),
            dx = _;
            for(range(-30, 31, 6),
                column = [here:0 + dx, here:1, here:2 + _];
                if(dx * dx + _ * _ <= 1024 &&
                    _ap_horizontal_distance(column, global_ap:'home') <= global_ap_cave_radius ^ 2,
                    put(columns, null, column))
            )
        );
        scan = {'center' -> here, 'columns' -> sort_key(columns, _ap_horizontal_distance(_, here)), 'index' -> 0,
            'found' -> [], 'done' -> false, 'tick' -> tick_time(), 'dimension' -> p ~ 'dimension'};
        global_ap:'cave_scan' = scan
    );
    if(scan:'done', return(false));
    for(range(12),
        if(scan:'index' >= length(scan:'columns'), break());
        pocket = _ap_cave_pocket(scan:'columns':(scan:'index'));
        scan:'index' = scan:'index' + 1;
        if(pocket != null, put(get(scan, 'found'), null, pocket))
    );
    if(scan:'index' >= length(scan:'columns'),
        scan:'done' = true;
        _ap_trace(p, 'cave_scan_finished', {'center' -> scan:'center', 'caves' -> scan:'found'})
    );
    !scan:'done'
);

// Heads for the nearest unexplored cave the scan found, carving a staircase to it when there is no walking path.
// A cave that stays out of reach after three blocked tries is skipped.
_ap_mine_cave_target(p, mine) -> (
    if(_ap_cave_scan_step(p),
        _ap_mine_intent('looking for caves nearby');
        return(true)
    );
    tried = global_ap:'cave_tried';
    here = pos(p);
    found = global_ap:'cave_scan':'found';
    // A cave reached counts as done; it is explored from there like any other open cave.
    for(found,
        if((has(global_ap:'graph', _) || _ap_distance(_ap_center(_), here) <= 36) && if(has(tried, _), tried:_, 0) < 3,
            put(tried, _, 3);
            _ap_trace(p, 'cave_reached', {'cave' -> _}))
    );
    caves = filter(found, loaded(_) && air(_) && block_light(_) == 0 && if(has(tried, _), tried:_, 0) < 3 &&
        !_ap_zone_explored(_));
    if(length(caves) == 0, global_ap:'cave_goal' = null; return(false));
    // Keep heading for the chosen cave until it is reached or given up, rather than switching to whichever one
    // happens to be nearest after each step.
    target = global_ap:'cave_goal';
    if(target == null || !_ap_contains(caves, target),
        target = sort_key(caves, _ap_distance(_ap_center(_), here)):0;
        global_ap:'cave_goal' = target
    );
    before = global_ap:'retry_at';
    _ap_head_for(p, _ap_center(target), 'Cave mining: heading for a cave at y=' + target:1,
        'the cave at y=' + target:1);
    if(global_ap:'retry_at' > before,
        put(tried, target, if(has(tried, target), tried:target, 0) + 1);
        _ap_trace(p, 'cave_unreachable', {'cave' -> target, 'tries' -> tried:target})
    );
    true
);

_ap_mine_descend(p, mine) -> (
    here = _ap_cell(p);
    _ap_mine_intent(if(mine:'style' == 'caving', 'digging down until a cave opens up',
        'digging a staircase down to y=' + _ap_branch_level()) + ' (y=' + here:1 + ')');
    if(mine:'style' == 'caving',
        // Stop digging as soon as an open cave or mineshaft is in reach.
        if(length(_ap_cave_nodes(p)) >= 6 || here:1 <= _ap_cave_floor(),
            mine:'phase' = 'mine';
            _ap_trace(p, 'cave_found', {'pos' -> here, 'open_cells' -> length(_ap_cave_nodes(p))});
            _ap_save(p);
            return()
        )
    ,
        level = _ap_branch_level();
        if(here:1 <= level,
            mine:'phase' = 'mine';
            mine:'tunnel' = {'origin' -> here, 'base' -> global_ap:'mining_direction', 'turns' -> 0, 'i' -> 0,
                'side' -> 0, 'j' -> 0, 'branched' -> -1, 'blocked' -> false};
            _ap_trace(p, 'branch_level_reached', {'origin' -> here, 'direction' -> global_ap:'mining_direction'});
            _ap_save(p);
            return()
        );
        if(has(global_ap:'excavated', here) && _ap_mine_seal_stair(p, here, global_ap:'mining_direction'), return());
        if(_ap_mine_known_stair(p, mine), return())
    );
    if(_ap_mine_ores(p, mine), return());
    if(mine:'style' == 'caving' && (_ap_mine_into_cave(p, mine) || _ap_mine_cave_target(p, mine)), return());
    if(_ap_mine_stair(p, mine),
        mine:'detour' = 0;
        return()
    );
    if(mine:'style' == 'caving', mine:'phase' = 'mine'; return());
    // Water, lava or loose ground under every step down: tunnel on level until the ground below is safe.
    if(_ap_mine_detour(p, mine), return());
    // No safe way further down: branch mine at this depth when it is deep enough.
    if(here:1 <= _ap_branch_level() + 32, mine:'depth' = here:1; return());
    mine:'failures' += 1;
    if(mine:'failures' >= 3, mine:'finished' = true);
    _ap_blocked('Blocked: no safe staircase further down for branch mining')
);

// Dark, open cave or mineshaft floor (headroom above two blocks) that no torch has lit yet. Covered floor well below
// the entrance counts too when daylight still reaches it, as in the mouth of a big cave, and so does the open floor
// of a deep pit or ravine.
_ap_cave_nodes(p) -> (
    visited = global_ap:'cave_visited';
    home = global_ap:'home';
    filter(keys(global_ap:'graph'), loaded(_) && block_light(_) == 0 &&
        (sky_light(_) == 0 || (_:1 <= home:1 - 4 && !_ap_open_sky(_)) || _:1 <= home:1 - 10) &&
        !has(global_ap:'excavated', _) && _ap_clear(_ + [0, 2, 0]) &&
        _ap_horizontal_distance(_, home) <= global_ap_cave_radius ^ 2 && !_ap_zone_explored(_) &&
        (cell = _; first(visited, _ap_distance(_, cell) <= 9) == null))
);

// Caves are explored area by area. An area is 16 blocks across and 8 high, so cave layers at different depths
// are separate areas. Explored areas are saved with the mine.
_ap_zone_key(cell) -> str(floor(cell:0 / 16)) + '_' + str(floor(cell:1 / 8)) + '_' + str(floor(cell:2 / 16));

_ap_zone_explored(cell) -> (
    mine = global_ap:'mine';
    mine != null && type(mine:'explored') == 'map' && has(mine:'explored', _ap_zone_key(cell))
);

_ap_zone_done(p, key, why) -> (
    mine = global_ap:'mine';
    if(mine == null, return());
    if(type(mine:'explored') != 'map', mine:'explored' = {});
    explored = mine:'explored';
    if(has(explored, key), return());
    put(explored, key, tick_time());
    _ap_trace(p, 'cave_area_explored', {'area' -> key, 'why' -> why, 'explored' -> length(explored)});
    _ap_save(p)
);

// Time spent in each cave area while exploring; an area explored for two minutes is done even if dark corners
// remain, so the miner moves on instead of circling it.
_ap_cave_clock(p) -> (
    mine = global_ap:'mine';
    if(mine:'style' != 'caving' || mine:'phase' != 'mine', return());
    key = _ap_zone_key(_ap_cell(p));
    if(length(global_ap:'zone_ticks') > 512, global_ap:'zone_ticks' = {});
    ticks = global_ap:'zone_ticks';
    t = if(has(ticks, key), ticks:key, 0) + 1;
    put(ticks, key, t);
    if(t >= global_ap_cave_dwell && has(global_ap:'zone_seen', key), _ap_zone_done(p, key, 'explored for two minutes'))
);

// The way out of explored caves: the side with the fewest explored areas ahead (at this depth and the layer below)
// within reach of the entrance. The current heading wins a tie, so staircases and tunnels stay straight.
_ap_cave_heading(p) -> (
    here = _ap_cell(p);
    home = global_ap:'home';
    current = global_ap:'mining_direction';
    scored = map(global_ap_directions,
        d = _;
        ahead = map([8, 16, 24, 32], here + d * _);
        out = length(filter(ahead, _ap_horizontal_distance(_, home) > global_ap_cave_radius ^ 2));
        seen = length(filter(ahead, _ap_zone_explored(_) || _ap_zone_explored(_ - [0, 8, 0])));
        [d, out * 10 + seen, if(d == current, 0, 1)]);
    sort_key(scored, [_:1, _:2]):0:0
);

_ap_cave_work(p, mine) -> (
    if(_ap_mine_ores(p, mine), return());
    here = pos(p);
    zone = _ap_zone_key(_ap_cell(p));
    all_nodes = _ap_cave_nodes(p);
    // Unlit cave floor seen from earlier survey windows, so exploration does not stop at the edge of this one.
    frontier = global_ap:'cave_frontier';
    for(all_nodes, if(length(frontier) < 256, put(frontier, _, true)));
    // The area at hand is finished before moving on; once no dark floor is left in an area where some was seen, it
    // counts as explored. Rock a staircase is cut through toward a cave does not count.
    seen = global_ap:'zone_seen';
    for(all_nodes, put(seen, _ap_zone_key(_), true));
    if(has(seen, zone) && first(all_nodes, _ap_zone_key(_) == zone) == null,
        _ap_zone_done(p, zone, 'no dark floor left'));
    nodes = filter(all_nodes, _ap_distance(_ap_center(_), here) >= 4);
    visited = global_ap:'cave_visited';
    for(slice(sort_key(nodes, [if(_ap_zone_key(_) == zone, 0, 1), _ap_distance(_ap_center(_), here)]), 0,
        min(6, length(nodes))),
        goal = _;
        put(visited, null, goal);
        if(length(visited) > 300, delete(visited, 0));
        if(_ap_travel(p, goal, 'Cave mining: exploring dark passages'),
            mine:'tunnel_steps' = 0;
            return()
        )
    );
    for(keys(frontier),
        cell = _;
        if(!loaded(cell) || block_light(cell) > 0 || _ap_distance(_ap_center(cell), here) < 16 ||
            _ap_zone_explored(cell) || first(visited, _ap_distance(_, cell) <= 9) != null, delete(frontier, cell))
    );
    if(length(frontier) > 0,
        goal = sort_key(keys(frontier), _ap_distance(_ap_center(_), here)):0;
        _ap_mine_intent('heading back to unexplored cave at ' + str(goal));
        if(_ap_mine_goto(p, goal), return());
        delete(frontier, goal)
    );
    // Explored out: carve to the next unexplored cave found nearby, else head for unexplored ground: drop to a
    // lower ledge, dig down or tunnel sideways, toward the side with the fewest explored areas.
    if(_ap_mine_cave_target(p, mine), return());
    _ap_mine_intent('no unexplored cave in reach; digging toward new caves');
    heading = _ap_cave_heading(p);
    if(heading != global_ap:'mining_direction',
        global_ap:'mining_direction' = heading;
        _ap_trace(p, 'cave_heading', {'direction' -> heading, 'pos' -> _ap_cell(p)})
    );
    if(_ap_descend(p, null, false, 'explore'), return());
    if(_ap_cell(p):1 > _ap_cave_floor() && _ap_mine_stair(p, mine), return());
    if(_ap_cave_tunnel(p, mine), return());
    _ap_trace(p, 'cave_mining_exhausted', {'pos' -> _ap_cell(p)});
    mine:'finished' = true
);

_ap_cave_tunnel(p, mine) -> (
    if(mine:'tunnel_steps' > 160, return(false));
    here = _ap_cell(p);
    current = global_ap:'mining_direction';
    for([current, _ap_turn(current), [0, 0, 0] - _ap_turn(current), [0, 0, 0] - current],
        d = _;
        next = here + d;
        cells = [next + [0, 1, 0], next];
        if(_ap_horizontal_distance(next, global_ap:'home') > global_ap_cave_radius ^ 2 ||
            !_ap_safe_floor(next + [0, -1, 0]) || !all(cells, _ap_clear(_) || _ap_safe_dig(p, _, false)), continue());
        if(_ap_begin_terrain(p, filter(cells, !_ap_clear(_)), next, 'clear'),
            global_ap:'mining_direction' = d;
            mine:'tunnel_steps' += 1;
            return(true)
        )
    );
    false
);

// Digs one tunnel cell from prev into next and closes openings around it; 'busy', 'done' or 'blocked'.
_ap_tunnel_advance(p, prev, next, d, last) -> (
    here = _ap_cell(p);
    up = [0, 1, 0];
    // Once an end is being closed it stays closed; digging it out again would only repeat the closing.
    closing = global_ap:'mine':'tunnel':'closing';
    if(closing != null, return(_ap_tunnel_close(p, closing)));
    t = global_ap:'mine':'tunnel';
    if(here != next && _ap_tunnel_dug(next, d, last),
        // Cells this miner just cleared are counted apart from ones found already dug.
        if(t:'cleared' != next, put(t, 'old', if(type(t:'old') == 'number', t:'old' + 1, 1)));
        return('done')
    );
    if(here == next, return(if(_ap_mine_seal_tunnel(p, next, d, last), 'busy', 'done')));
    if(here != prev, return(if(_ap_mine_goto(p, prev), 'busy', 'blocked')));
    cells = [next + up, next];
    if(!all(cells, _ap_clear(_) || _ap_safe_dig(p, _, false)), return(_ap_tunnel_close(p, cells)));
    uncleared = filter(cells, !_ap_clear(_));
    if(length(uncleared) > 0,
        if(!_ap_begin_terrain(p, uncleared, null, 'clear'), return('blocked'));
        put(t, 'cleared', next);
        put(t, 'dug', if(type(t:'dug') == 'number', t:'dug' + 1, 1));
        return('busy')
    );
    floor = next - up;
    if(!_ap_safe_floor(floor),
        if(!_ap_clear(floor), return(_ap_tunnel_close(p, cells)));
        // Usually a mined ore under the next step. With the step dug it can be seen and filled from here,
        // even when an earlier attempt from another position failed.
        delete(global_ap:'unsealable', floor);
        return(if(_ap_seal(p, floor), 'busy', _ap_tunnel_close(p, cells)))
    );
    if(_ap_begin_terrain(p, [], next, 'clear'), 'busy', 'blocked')
);

// A tunnel that cannot go on is closed at its end, so the dead end does not open into a cave.
_ap_tunnel_close(p, cells) -> (
    for([cells:1, cells:0],
        if(_ap_clear(_) && sky_light(_) == 0 && !has(global_ap:'unsealable', _) && _ap_seal(p, _),
            put(get(global_ap, 'mine', 'tunnel'), 'closing', cells);
            return('busy'))
    );
    'blocked'
);

_ap_branch_dir(t) -> if(t:'turns' == 0, t:'base', t:'turns' == 1, _ap_turn(t:'base'), [0, 0, 0] - _ap_turn(t:'base'));

// Main tunnels run 30 blocks in three directions from the staircase; side tunnels of 8 every third block.
// Already dug cells are passed quickly, so an existing mine is picked up where its tunnels end.
_ap_branch_work(p, mine) -> (
    if(_ap_mine_ores(p, mine) || _ap_mine_reseal(p), return());
    t = mine:'tunnel';
    if(t:'origin' == null, mine:'phase' = 'descend'; return());
    o = t:'origin';
    d = _ap_branch_dir(t);
    s = _ap_turn(d);
    span = _ap_branch_length(t);
    at = o + d * t:'i';
    // The next tunnel starts by walking to its first cell, so nothing walks back to a junction just to turn.
    if(t:'side' != 0,
        if(t:'j' >= global_ap_branch_side || t:'blocked',
            t:'side' = if(t:'side' == 1, -1, 0);
            t:'j' = 0;
            t:'blocked' = false;
            _ap_save(p);
            return()
        );
        step = s * t:'side';
        prev = at + step * t:'j';
        _ap_mine_intent('side tunnel ' + (t:'j' + 1) + '/' + global_ap_branch_side + ' at main block ' + t:'i');
        result = _ap_tunnel_advance(p, prev, prev + step, step, t:'j' + 1 >= global_ap_branch_side);
        if(result == 'done', t:'j' = t:'j' + 1; _ap_save(p),
            result == 'blocked', t:'blocked' = true; delete(t, 'closing'); _ap_trace(p, 'side_tunnel_blocked', {'at' -> prev + step}));
        return()
    );
    if(t:'i' > 0 && t:'i' % 3 == 0 && t:'branched' != t:'i' && !t:'blocked',
        t:'branched' = t:'i';
        t:'side' = 1;
        t:'j' = 0;
        _ap_save(p);
        return()
    );
    if(t:'i' >= span || t:'blocked',
        if(t:'turns' >= 2,
            old = if(type(t:'old') == 'number', t:'old', 0);
            dug = if(type(t:'dug') == 'number', t:'dug', 0);
            // A mine found already dug out is lengthened rather than finished without any new tunnel.
            if(old >= 10 && dug * 4 <= old && span < global_ap_branch_length * 4,
                t:'length' = span + global_ap_branch_length;
                t:'turns' = 0;
                t:'i' = 0;
                t:'side' = 0;
                t:'j' = 0;
                t:'branched' = -1;
                t:'blocked' = false;
                t:'old' = 0;
                t:'dug' = 0;
                _ap_trace(p, 'branch_mine_extended', {'origin' -> o, 'length' -> t:'length'});
                _ap_save(p);
                return()
            );
            _ap_trace(p, 'branch_mine_finished', {'origin' -> o});
            mine:'finished' = true;
            return()
        );
        t:'turns' = t:'turns' + 1;
        t:'i' = 0;
        t:'branched' = -1;
        t:'blocked' = false;
        _ap_trace(p, 'branch_direction', {'direction' -> _ap_branch_dir(t)});
        _ap_save(p);
        return()
    );
    _ap_mine_intent('main tunnel ' + (t:'i' + 1) + '/' + span + ' (direction ' + (t:'turns' + 1) + '/3)');
    result = _ap_tunnel_advance(p, at, at + d, d, t:'i' + 1 >= span);
    if(result == 'done', t:'i' = t:'i' + 1; _ap_save(p),
        result == 'blocked', t:'blocked' = true; delete(t, 'closing'); _ap_trace(p, 'main_tunnel_blocked', {'at' -> at + d}))
);

// Returns false only while preparing, so the essentials planner gathers tools, meals and torches.
_ap_mine_plan(p) -> (
    mine = global_ap:'mine';
    if(mine == null || mine:'style' != global_ap:'focus',
        mine = _ap_new_mine(global_ap:'focus', mine);
        global_ap:'mine' = mine
    );
    phase = mine:'phase';
    global_ap:'reason' = if(mine:'style' == 'caving', 'cave mining', 'branch mining') + ' (' + phase + ')';
    if(!global_ap:'stairs_traced', _ap_trace_known_stairs());
    if(phase == 'prepare', return(_ap_mine_prepare(p, mine)));
    if(phase != 'done' && _ap_mine_pickaxe(p, mine), return(true));
    if(phase == 'ascend', _ap_mine_ascend(p, mine); return(true));
    if(phase == 'deliver', _ap_mine_deliver(p, mine); return(true));
    if(phase == 'return', _ap_mine_return(p, mine); return(true));
    if(phase == 'done',
        _ap_halt(p);
        _ap_mine_intent('finished; spoils are in the chest');
        return(true)
    );
    global_ap:'mining_resource' = null;
    if(_ap_mine_stations(p, mine), return(true));
    if(_ap_mine_discard(p), return(true));
    reason = _ap_mine_leave_reason(p, mine);
    if(reason != null, _ap_mine_leave(p, mine, reason); return(true));
    if(_ap_mine_upkeep(p, mine), return(true));
    if(phase == 'descend', _ap_mine_descend(p, mine),
        mine:'style' == 'caving', _ap_cave_work(p, mine), _ap_branch_work(p, mine));
    true
);

_ap_plan(p) -> (
    global_ap:'working_focus' = false;
    if(_ap_equip_armor(p) || _ap_equip_shield(p), return());
    if(_ap_collect_kill_drops(p), return());
    // Finish the high logs and take the temporary pillar down before any other task walks away.
    if(_ap_scaffolded(global_ap:'tree'),
        global_ap:'working_focus' = bool(global_ap:'tree':'focus');
        if(global_ap:'wood_reason' == null, global_ap:'wood_reason' = 'Finish tree');
        _ap_work(p);
        return()
    );
    // Come back from a fishing trip before anything else depends on the usual search area.
    trip = global_ap:'trip';
    if(trip != null && (trip:'phase' == 'return' || !_ap_food_short(p)) &&
        _ap_trip_return(p), return());
    if(_ap_mining_focus() && _ap_mine_plan(p), return());
    ready = _ap_basics_ready(p);
    if(!ready && !_ap_mining_focus(),
        global_ap:'reason' = if(global_ap:'focus' == 'wood', 'harvesting wood', 'preparing essentials'));
    pending_here = first(global_ap:'pending_trees',
        _:'dimension' == current_dimension() &&
        _ap_horizontal_distance(_:'root', global_ap:'home') <= global_ap_search_radius ^ 2) != null;
    if(ready && global_ap:'focus' == null && global_ap:'tree' == null && !pending_here,
        if(_ap_sow(p), return());
        _ap_ready(p);
        return()
    );
    if(length(filter(_ap_inventory(p), _ == null)) == 0,
        _ap_blocked('Blocked: inventory full; free space for supplies');
        return()
    );
    if(global_ap:'survey' != null, _ap_survey_tick(p); return());
    if(global_ap:'tree' != null &&
        (global_ap:'tree':'dimension' != current_dimension() ||
            _ap_horizontal_distance(global_ap:'tree':'root', global_ap:'home') > global_ap_search_radius ^ 2),
        _ap_stash_tree(p)
    );
    if(_ap_collect_materials(p), return());
    if(_ap_make_torches(p), return());
    if(_ap_make_stew(p), return());
    if(global_ap:'focus' == 'wood' && _ap_focus(p), return());
    if(global_ap:'need_fuel' && _ap_fuel_slot(p) != null, global_ap:'need_fuel' = false);
    if((global_ap:'need_fuel' || _ap_resource_count(p, 'coal') < _ap_torch_batches(p)) && _ap_known_coal(p),
        _ap_close_crafting();
        if(_ap_mine_resource(p, 'coal'), return())
    );
    if(global_ap:'need_fuel',
        if(!_ap_gather_litter(p, 48), _ap_gather_wood(p, 'Fuel furnace'));
        return()
    );
    if(_ap_smelt_tick(p), return());
    if(_ap_tools_tick(p), return());
    if((p ~ 'hunger' <= 6 || p ~ 'health' < 12) && _ap_food_points(p) == 0 &&
        _ap_provision_food(p, false),
        if(global_ap:'tree' != null, _ap_stash_tree(p));
        return()
    );
    if(_ap_sow(p), return());
    item = _ap_next_craft(p);
    if(item != null,
        stone_needed = if(item == 'furnace', 8, (item ~ '^stone_') != null,
            if(_ap_contains(['stone_sword', 'stone_hoe'], item), 2, 3), 0);
        if(stone_needed > _ap_resource_count(p, 'stone') && _ap_pick_rank(p) >= 1,
            _ap_mine_resource(p, 'stone');
            return()
        );
        _ap_gather_wood(p, if(_ap_contains(['bread', 'bowl'], item), 'Prepare food',
            (item ~ '_hoe$') != null, 'Prepare farm', 'Create tools'));
        return()
    );
    metal = _ap_known_metal(p);
    if(metal != null && _ap_pick_rank(p) >= 2,
        _ap_mine_resource(p, metal);
        return()
    );
    if(_ap_food_short(p),
        if(global_ap:'tree' != null, _ap_stash_tree(p));
        _ap_provision_food(p, true);
        return()
    );
    if(_ap_torch_batches(p) > 0, _ap_gather_wood(p, 'Make torches'); return());
    if(_ap_return_surface(p), return());
    if(global_ap:'tree' != null || _ap_pending_tree(p),
        global_ap:'reason' = 'finishing trees';
        global_ap:'working_focus' = global_ap:'focus' == 'wood' && bool(global_ap:'tree':'focus');
        global_ap:'wood_reason' = if(global_ap:'working_focus', 'Collect wood', 'Finish tree');
        _ap_work(p);
        return()
    );
    if(global_ap:'focus' == 'wood',
        // Upkeep is done and the focus area has nothing to cut yet.
        global_ap:'reason' = 'harvesting wood';
        _ap_halt(p);
        _ap_intent('Wait: no safely reachable trees near the wood collection area', false);
        return()
    );
    _ap_ready(p)
);

_ap_follow_path(p) -> (
    if(length(global_ap:'path') == 0, return(false));
    path = global_ap:'path';
    here = pos(p);
    // Stay inside the waypoint's cell when rounding a corner; the final stance still uses 0.06.
    if(length(path) > 1 && p ~ 'on_ground' &&
        _ap_at_waypoint(here, path:0, 0.18) && _ap_walkable(path:0),
        passed = path:0;
        delete(path, 0);
        global_ap:'stuck_pos' = here;
        global_ap:'stuck_since' = time();
        _ap_trace(p, 'waypoint_passed', passed)
    );
    _ap_intent(if(global_ap:'travel' != null, global_ap:'wait_message',
        global_ap:'hunt' != null, 'Gather food: following ' + query(global_ap:'hunt', 'type'),
        'Navigate: moving to the next work position'), false);
    if(_ap_walk_step(p, global_ap:'path':0),
        reached = global_ap:'path':0;
        delete(global_ap:'path', 0);
        _ap_trace(p, 'waypoint_reached', reached)
    );
    if(length(global_ap:'path') == 0,
        global_ap:'goal' = null;
        if(global_ap:'travel' != null,
            global_ap:'travel' = null;
            _ap_survey_start(p)
        )
    );
    true
);

_ap_start(p) -> (
    _ap_require(p ~ 'gamemode' == 'survival', 'Autoplay only operates in survival mode.');
    _ap_navigation_dimension(p);
    global_ap:'active' = true;
    global_ap:'reason' = 'preparing essentials';
    // A mine under way keeps its home, so chests and the entrance stay where they were when control returns.
    if(length(global_ap:'mining_route') == 0,
        mine_home = _ap_mine_home(p);
        global_ap:'home' = if(mine_home != null, mine_home, _ap_cell(p)));
    global_ap:'anchor' = _ap_cell(p);
    global_ap:'dimension' = p ~ 'dimension';
    global_ap:'expected' = _ap_rotation(p ~ 'location');
    global_ap:'recent' = [];
    global_ap:'look_target' = null;
    global_ap:'camera_tick' = -1;
    global_ap:'recovering' = false;
    global_ap:'reset_view' = false;
    global_ap:'blocked' = {};
    global_ap:'blocked_steps' = {};
    global_ap:'blocked_step' = null;
    global_ap:'building_blocked' = {};
    global_ap:'mining_target' = null;
    global_ap:'mining_rejected' = {};
    global_ap:'jump_tick' = -1;
    global_ap:'last_motion' = null;
    global_ap:'ignored_items' = {};
    global_ap:'loot_started' = {};
    global_ap:'ignored_food' = {};
    global_ap:'searched' = [];
    global_ap:'hunt' = null;
    global_ap:'travel' = null;
    global_ap:'scan' = null;
    global_ap:'last_scan' = null;
    global_ap:'trip' = null;
    global_ap:'fishing' = null;
    global_ap:'fish_exhausted' = {};
    global_ap:'farm_skip' = {};
    global_ap:'grass_budget' = 24;
    global_ap:'focus_idle_until' = 0;
    global_ap:'leaf_since' = 0;
    global_ap:'retry_at' = 0;
    global_ap:'chest_screen' = null;
    global_ap:'unsealable' = {};
    global_ap:'reseal' = [];
    global_ap:'cave_visited' = [];
    global_ap:'cave_frontier' = {};
    global_ap:'carve_blocked' = {};
    global_ap:'heading' = null;
    global_ap:'swim' = null;
    global_ap:'swim_next' = 0;
    global_ap:'escape_tried' = {};
    global_ap:'vein_tried' = {};
    global_ap:'ore_failures' = {};
    global_ap:'sight_failures' = {};
    // Saved timers come from an earlier activation or server run.
    if(global_ap:'mine' != null,
        put(get(global_ap, 'mine'), 'route_since', time());
        if(global_ap:'mine':'delivered' > tick_time(), put(get(global_ap, 'mine'), 'delivered', tick_time()))
    );
    global_ap:'stuck_pos' = pos(p);
    global_ap:'stuck_since' = time();
    _ap_command(p, 'stop');
    _ap_intent('Navigate: surveying safe terrain', false);
    _ap_survey_start(p);
    print(p, '[autoplay] ' + if(_ap_mining_focus(), 'Preparing to mine', 'Preparing tools, a furnace, food and torches') +
        '. Move or look to resume; /autoplay stop disables automation.')
);

_ap_tick(p) -> (
    if(global_ap == null || !global_ap:'enabled', return());
    _ap_navigation_dimension(p);
    s = _ap_watch_menu(p);
    location = p ~ 'location';
    keys_down = first(p ~ 'input', _) != null;
    if(!global_ap:'active',
        if(keys_down || _ap_changed(global_ap:'sample', location) ||
            screen_property(s, 'type') != 'inventory' || screen_property(s, 'cursor') != null ||
            p ~ 'gamemode' != 'survival' || p ~ 'pose' != 'standing' ||
            !p ~ 'on_ground' || liquid(_ap_cell(p)) ||
            !all(screen_property(s, 'crafting_grid'):'slots', inventory_get(s, _) == null),
            _ap_mark_activity(p);
            return()
        );
        if(time() - global_ap:'last_activity' >= 1000 * global_ap:'timeout', _ap_start(p));
        return()
    );
    if(global_ap:'reset_view' || p ~ 'dimension' != global_ap:'dimension',
        global_ap:'reset_view' = false;
        global_ap:'dimension' = p ~ 'dimension';
        global_ap:'home' = _ap_cell(p);
        global_ap:'mining_route' = [];
        global_ap:'trip' = null;
        global_ap:'fishing' = null;
        global_ap:'blocked_steps' = {};
        global_ap:'blocked_step' = null;
        global_ap:'building_blocked' = {};
        global_ap:'expected' = _ap_rotation(location);
        global_ap:'recent' = [];
        global_ap:'look_target' = null;
        _ap_recover(p, 'player relocated; replanning')
    );
    if(keys_down || _ap_manual_rotation(_ap_rotation(location), global_ap:'expected', global_ap:'recent', time()),
        _ap_release(p, 'Control returned: movement or mouse input.', false);
        return()
    );
    if(p ~ 'health' <= 0, _ap_recover(p, 'waiting for respawn'); return());
    if(p ~ 'gamemode' != 'survival' || p ~ 'is_riding' || p ~ 'flying',
        _ap_recover(p, 'waiting for normal survival movement');
        return()
    );
    // In water autoplay swims: after fish, or straight back to land, instead of waiting there.
    if(global_ap:'swim' != null || _ap_water(_ap_cell(p)) || _ap_water(_ap_cell(p) + [0, 1, 0]),
        _ap_swim_tick(p);
        return()
    );
    if(p ~ 'air' < 100 || liquid(_ap_cell(p)) || p ~ 'is_burning',
        _ap_recover(p, 'waiting for safe footing, air and fire to clear');
        return()
    );
    if(!(screen_property(s, 'type') == 'inventory' || s == global_ap:'craft_screen' || s == global_ap:'furnace_screen' ||
        s == global_ap:'chest_screen' ||
        (global_ap:'operation' != null && _ap_contains(['open', 'open_furnace', 'open_chest'], global_ap:'operation':'kind'))),
        // Clicks autoplay did not ask for are cancelled while it is active, so an untracked workstation menu was
        // opened by its own placement click landing on that block. Close it instead of waiting for it forever.
        if(_ap_contains(['crafting', 'furnace', 'blast_furnace', 'smoker', 'anvil', 'smithing', 'stonecutter',
            'loom', 'grindstone', 'cartography_table', 'enchantment', 'brewing_stand', 'generic_9x3', 'generic_9x6'],
            screen_property(s, 'type')),
            type = screen_property(s, 'type');
            global_ap:'menu_busy' = true;
            close_screen(s);
            global_ap:'menu_busy' = false;
            _ap_trace(p, 'unexpected_menu_closed', {'type' -> type, 'operation' -> global_ap:'operation'});
            _ap_recover(p, 'closed a ' + type + ' menu opened by a misplaced click');
            return()
        );
        _ap_recover(p, 'waiting for the current menu to close');
        return()
    );
    if((p ~ 'on_ground' || global_ap:'terrain' == null || global_ap:'terrain':'kind' != 'descend') &&
        _ap_defend(p), return());
    if(global_ap:'operation' != null, _ap_operation_tick(p); return());
    if(_ap_terrain_tick(p), return());
    if(_ap_recovery_tick(p), return());
    if(tick_time() >= global_ap:'next_work' && _ap_food_tick(p), return());
    if(p ~ 'health' < 12 && p ~ 'hunger' >= 18,
        _ap_intent('Recover: waiting for health to regenerate', false);
        _ap_halt(p);
        return()
    );
    if(screen_property(s, 'type') == 'inventory' && _ap_light_tick(p), return());
    if(global_ap:'hunt' != null,
        // The chase, aim and swings run every tick, like a player; whether it is still prey is checked less often.
        _ap_hunt(p, global_ap:'hunt');
        if(global_ap:'hunt' != null, _ap_follow_path(p); return())
    );
    if(_ap_mine_below(), _ap_mine_breadcrumb(p); _ap_cave_clock(p));
    if(_ap_follow_path(p), return());
    if(global_ap:'survey' != null,
        if(tick_time() >= global_ap:'next_work',
            global_ap:'next_work' = tick_time() + 4;
            _ap_survey_tick(p)
        );
        return()
    );
    if(global_ap:'scan' != null, _ap_scan_tick(p); return());
    // Upkeep mining continues on its own only while there is no wood focus to return to.
    if(global_ap:'mining_resource' != null && !_ap_scaffolded(global_ap:'tree') &&
        (global_ap:'focus' != 'wood' || global_ap:'focus_idle_until' > time()) &&
        _ap_mine_resource(p, global_ap:'mining_resource':0), return());
    if(global_ap:'furnace_screen' != null && _ap_smelt_tick(p), return());
    if(global_ap:'retry_at' > time(),
        _ap_intent(global_ap:'wait_message', false);
        return()
    );
    if(global_ap:'retry_at' != 0,
        global_ap:'retry_at' = 0;
        _ap_survey_start(p)
    );
    if(tick_time() < global_ap:'next_work', return());
    global_ap:'next_work' = tick_time() + 4;
    _ap_plan(p)
);

start() -> (
    p = player();
    if(p == null, print('[autoplay] This command requires a player.'); return(0));
    _ap_init(p);
    _ap_release(p, 'AFK monitoring re-armed.', false);
    global_ap:'opt_out' = false;
    global_ap:'enabled' = true;
    global_ap:'reason' = 'waiting for inactivity';
    _ap_save(p);
    print(p, '[autoplay] Essentials preparation starts after ' + global_ap:'timeout' +
        ' seconds of inactivity. Missing supplies are searched for within ' + global_ap_search_radius + ' blocks;' +
        ' food may also come from mushrooms, crops, and fish in rivers spotted within ' + global_ap_scan_range + ' blocks.');
    1
);

essentials() -> (
    if(player() == null, print('[autoplay] This command requires a player.'); return(0));
    _ap_init(player());
    global_ap:'focus' = null;
    start()
);

harvest_wood() -> (
    if(player() == null, print('[autoplay] This command requires a player.'); return(0));
    _ap_init(player());
    global_ap:'focus' = 'wood';
    start();
    print(player(), '[autoplay] Focus: collect wood. Other upkeep only goes first when urgent or already under way,' +
        ' or while no tree is ready to cut.');
    1
);

mine_caving() -> _ap_mining_command('caving');
mine_branch() -> _ap_mining_command('branch');

_ap_mining_command(style) -> (
    p = player();
    if(p == null, print('[autoplay] This command requires a player.'); return(0));
    _ap_init(p);
    mine = global_ap:'mine';
    if(mine == null || mine:'style' != style || mine:'phase' == 'done', global_ap:'mine' = _ap_new_mine(style, mine));
    global_ap:'focus' = style;
    start();
    print(p, '[autoplay] Focus: ' + if(style == 'caving',
        'cave mining. Finds a cave or digs down until one opens, explores it and puts on copper or better armor first.',
        'branch mining. Digs a staircase to y=' + _ap_branch_level() + ' and closes off any caves it crosses.'));
    print(p, '[autoplay] Before going down: ' + global_ap_mine_meals + ' meals, ' + global_ap_mine_torches +
        ' torches, wood for ' + global_ap_mine_sticks + ' sticks and a spoils chest next to the entrance.');
    1
);

timeout(seconds) -> (
    p = player();
    if(p == null, print('[autoplay] This command requires a player.'); return(0));
    _ap_init(p);
    global_ap:'timeout' = seconds;
    _ap_mark_activity(p);
    _ap_save(p);
    print(p, '[autoplay] Inactivity timeout: ' + seconds + ' seconds.');
    1
);

stop() -> (
    p = player();
    if(p == null, print('[autoplay] This command requires a player.'); return(0));
    _ap_init(p);
    global_ap:'opt_out' = true;
    _ap_release(p, 'Disabled. Any unfinished tree is retained for the next harvest command.', true);
    _ap_save(p);
    print(p, '[autoplay] Disabled.');
    1
);

status() -> (
    p = player();
    if(p == null, print('[autoplay] This command requires a player.'); return(0));
    _ap_init(p);
    print(p, '[autoplay] ' + if(global_ap:'active', 'active', global_ap:'enabled', 'armed', 'disabled') +
        '; timeout ' + global_ap:'timeout' + 's; ' + global_ap:'reason');
    print(p, '[autoplay] Missing tools: ' + str(_ap_missing_tools(p)) + '; food: ' +
        _ap_food_points(p) + '/' + global_ap_food_reserve + ' nourishment; torches: ' +
        _ap_count(p, 'torch') + '/' + global_ap_torch_reserve + '; focus: ' +
        if(global_ap:'focus' == 'wood', 'collect wood', global_ap:'focus' == 'caving', 'cave mining',
            global_ap:'focus' == 'branch', 'branch mining', 'none (essentials only)'));
    print(p, '[autoplay] Equipment: ' + str(map(global_ap_equipment,
        slot = _ap_tool(p, _); if(slot == null, _ + ': missing', _ap_inventory(p):slot:0))) +
        '; crafting table: ' + if(global_ap:'table_owned', 'placed', _ap_count(p, 'crafting_table') > 0, 'carried',
            _ap_nearby_station('crafting_table') != null, 'available nearby', 'needed') +
        '; furnace: ' + if(global_ap:'furnace_owned', 'placed', _ap_count(p, 'furnace') > 0, 'carried',
            _ap_nearby_station('furnace') != null, 'available nearby', 'needed'));
    if(global_ap:'tree' != null,
        print(p, '[autoplay] Unfinished tree: ' + str(global_ap:'tree':'root') +
            ' in ' + global_ap:'tree':'dimension'));
    if(length(global_ap:'pending_trees') > 0,
        print(p, '[autoplay] Trees awaiting completion: ' + length(global_ap:'pending_trees')));
    waters = global_ap:'navigation':'waters';
    print(p, '[autoplay] Food sources: mushrooms ' + _ap_mushroom_count(p) + ', wheat ' + _ap_count(p, 'wheat') +
        ', seeds ' + reduce(global_ap_seed_order, _a + _ap_count(p, _), 0) + '; farmland known ' +
        length(global_ap:'navigation':'farmland') + ' (' + _ap_owned_farmland() + ' tilled by autoplay); water seen: ' +
        length(filter(waters, _:'kind' == 'river')) + ' river(s), ' + length(filter(waters, _:'kind' == 'open')) +
        ' open' + if(global_ap:'trip' != null, '; fishing trip: ' + global_ap:'trip':'phase', ''));
    mine = global_ap:'mine';
    if(_ap_mining_focus() && mine != null,
        print(p, '[autoplay] Mining (' + mine:'style' + '): ' + mine:'phase' +
            if(mine:'phase' == 'ascend', ' to ' + mine:'reason' + if(mine:'lost', ', digging straight up', ''), '') +
            '; meals ' + _ap_meal_count(p) + '/' + global_ap_mine_meals + ', torches ' + _ap_count(p, 'torch') + '/' +
            global_ap_mine_torches + ', stick wood ' + _ap_stick_supply(p) + '/' + global_ap_mine_sticks +
            '; chests ' + length(mine:'chests') + '; trail back ' + length(global_ap:'mining_route') + ' points' +
            if(mine:'style' == 'branch', '; level y=' + _ap_branch_level(),
                '; explored cave areas ' + if(type(mine:'explored') == 'map', length(mine:'explored'), 0)))
    );
    print(p, '[autoplay] /autoplay start | essentials | harvest wood | mining caving | mining branch | ' +
        'timeout <seconds> | status | trace | stop');
    1
);

trace_dump() -> (
    p = player();
    if(p == null, print('[autoplay] This command requires a player.'); return(0));
    _ap_init(p);
    _ap_trace(p, 'requested_dump', null);
    if(!_ap_flush_trace(p), print(p, '[autoplay] Navigation log could not be saved; see the server log.'); return(0));
    print(p, '[autoplay] Saved ' + length(global_ap_navigation_log) + ' records to ' +
        _ap_trace_resource(p) + '.json and two minutes of history to ' + _ap_history_resource(p) +
        '.json in the autoplay app data directory.');
    1
);

__on_start() -> if(player() != null, _ap_init(player()));
__on_tick() -> (
    p = player();
    if(p == null || global_ap == null || !global_ap:'enabled', return());
    // Expression errors bypass try(); a failed tick must not leave /player actions running.
    if(global_ap:'tick_running',
        global_ap:'tick_running' = false;
        _ap_recover(p, 'script error; retrying after replanning (see server log)')
    );
    global_ap:'tick_running' = true;
    was_active = global_ap:'active';
    in_dimension(p,
        try((_ap_tick(p); _ap_turn_camera(p); _ap_hud(p)), 'exception',
            error = str(_);
            logger('error', '[autoplay] ' + (p ~ 'name') + ': ' + error + ' ' + str(_trace));
            global_ap:'menu_busy' = false;
            _ap_recover(p, error);
            _ap_hud(p)
        )
    );
    if(was_active || global_ap:'active', _ap_trace(p, 'tick', null));
    global_ap:'tick_running' = false
);
__on_close() -> (
    if(global_ap == null, return());
    p = player();
    if(p != null,
        _ap_release(p, 'App unloaded.', true);
        _ap_close_crafting();
        _ap_close_furnace();
        _ap_save(p)
    )
);
__on_player_disconnects(p, reason) -> if(global_ap != null, _ap_release(p, 'Disconnected.', true));
__on_player_dies(p) -> if(global_ap != null, _ap_recover(p, 'waiting for respawn'));
_ap_rearm(p) -> (
    _ap_init(p);
    global_ap:'enabled' = !global_ap:'opt_out';
    _ap_mark_activity(p)
);
__on_player_connects(p) -> _ap_rearm(p);
__on_player_respawns(p) -> (
    _ap_rearm(p);
    if(global_ap:'active', global_ap:'reset_view' = true; _ap_recover(p, 'respawning'))
);
__on_player_changes_dimension(p, from, from_dimension, to, to_dimension) -> (
    if(global_ap != null && global_ap:'active',
        global_ap:'reset_view' = true;
        _ap_recover(p, 'changing dimension')
    )
);
__on_player_message(p, message) -> (
    if(global_ap != null && global_ap:'active', _ap_release(p, 'Control returned: chat input.', false));
    _ap_mark_activity(p)
);
__on_player_command(p, command) -> (
    if(global_ap != null && global_ap:'active', _ap_release(p, 'Control returned: command input.', false));
    _ap_mark_activity(p)
);
__on_player_takes_damage(p, amount, source, attacker) -> (
    if(global_ap != null,
        global_ap:'last_attacker' = attacker;
        global_ap:'last_hurt' = time()
    );
    null
);
__on_player_switches_slot(p, from, to) -> if(global_ap != null && !global_ap:'active', _ap_mark_activity(p));
__on_player_uses_item(p, stack, hand) -> (
    if(global_ap == null || !global_ap:'active', _ap_mark_activity(p); return());
    if(global_ap:'recovering' && !global_ap:'defending', return('cancel'));
    if(global_ap:'operation' != null && global_ap:'operation':'kind' == 'eat' &&
        !has(global_ap_food, stack:0), 'cancel')
);
__on_player_swings_hand(p, hand) -> if(global_ap != null && !global_ap:'active', _ap_mark_activity(p));
__on_player_drops_item(p) -> (
    if(global_ap != null && global_ap:'active', _ap_release(p, 'Control returned: drop input.', false));
    _ap_mark_activity(p)
);
__on_player_drops_stack(p) -> __on_player_drops_item(p);
__on_player_clicks_block(p, b, face) -> (
    if(global_ap == null || !global_ap:'active', _ap_mark_activity(p); return());
    if(global_ap:'recovering', return('cancel'));
    op = global_ap:'operation';
    if(op == null || op:'kind' != 'break' || op:'target' != pos(b) || op:'expected' != str(b), 'cancel')
);
__on_player_breaks_block(p, b) -> __on_player_clicks_block(p, b, null);
__on_player_right_clicks_block(p, stack, hand, b, face, hit) -> (
    if(global_ap == null || !global_ap:'active', _ap_mark_activity(p); return());
    if(global_ap:'recovering', return('cancel'));
    op = global_ap:'operation';
    if(op != null && op:'kind' == 'eat',
        return(if(has(global_ap_food, stack:0) && !_ap_plantable_food(stack:0) && _ap_food_surface(b), null, 'cancel'))
    );
    if(op == null || !_ap_contains(['plant', 'table', 'open', 'forage', 'furnace', 'open_furnace', 'pillar', 'build', 'torch',
            'sow', 'till', 'chest', 'open_chest', 'seal'], op:'kind') ||
        op:'target' != pos(b) ||
        (op:'kind' == 'torch' && (face != 'up' || stack == null || stack:0 != 'torch' || !air(op:'result'))) ||
        (_ap_contains(['build', 'seal'], op:'kind') && (face != op:'face' || stack == null || stack:0 != op:'expected')) ||
        (_ap_contains(['sow', 'till'], op:'kind') && (stack == null || stack:0 != op:'item')) ||
        (_ap_contains(['plant', 'table', 'furnace', 'pillar', 'sow', 'till', 'chest'], op:'kind') && face != 'up'), 'cancel')
);
__on_player_attacks_entity(p, target) -> (
    if(global_ap == null || !global_ap:'active', _ap_mark_activity(p); return());
    if(global_ap:'defending',
        if(query(target, 'type') == 'player' || !_ap_contains(global_ap:'threats', target), 'cancel')
    ,
        if(global_ap:'hunt' != target || !_ap_prey(target), 'cancel')
    )
);
__on_player_interacts_with_entity(p, target, hand) -> (
    if(global_ap != null && global_ap:'active', return('cancel'));
    _ap_mark_activity(p)
);
