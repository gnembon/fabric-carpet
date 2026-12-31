// Scarpet tests are destructive: load this app in a disposable overworld.
// Use /tests runall or /tests run <name>; single-test names are suggested without spaces.
// Runs start on the next server tick so nested run() calls complete before their results are checked.
// Player cases run last in a task and dock Minecraft access between normal ticks; do not use game_tick() in them.
// Argument cases briefly load tests_arguments as an app with /tests_arguments <type> <value> commands.
// /tests run argument_int checks one argument type; runall includes every built-in argument type.
// Visual draw_shape cases use nearby player-relative positions, separate from the destructive fixtures.
// A single selected case is centered 6 blocks ahead; runall keeps every case in a compact gallery.
// Face an open area: gallery specimens are spaced 8 blocks apart and expire after 6000 ticks.
// Labels above each specimen describe its expected appearance; transformation pairs put the reference on the left.
// Walk around to inspect them with a Carpet client; passes confirm API calls, not rendering.
// The gallery does not modify terrain or follow the player. Vanilla particles are not equivalent.
// As the controller app of a server, e.g. with ./gradlew runScarpetServer -PscarpetApp=tests, it runs the tests that
// don't need a player right away, and stops the server with exit status 0 if they all passed.

// Test suites are imported by the functions that need them, not when the app loads or reads its config,
// so that loading it (e.g. outside of Minecraft for run_vanilla_tests) doesn't pull in the in-game suites.

__config() -> {
    // as the controller app, the tests run once, for the server
    'scope' -> if(system_info('app_controls_server'), 'global', 'player'),
    'command_permission' -> 'players',
    'commands' -> {
        'runall' -> 'runall',
        'run <name>' -> 'run_test'
    },
    'arguments' -> {
        // test names are only collected, importing the suites, when suggestions are requested
        'name' -> {'type' -> 'term', 'suggester' -> _(args) -> _test_names()}
    }
};

_import_suites() -> (
    import('tests_arguments', 'argument_tests');
    import('tests_language', 'language_tests');
    import('tests_world', 'world_tests');
    import('tests_entities', 'entity_tests');
    import('tests_player', 'player_tests', 'player_tests_cleanup');
    import('tests_inventory', 'inventory_tests');
    import('tests_menus', 'menu_tests', 'menu_tests_cleanup');
    import('tests_auxiliary', 'auxiliary_tests');
    import('tests_shapes', 'shape_tests')
);

_test_name(name) -> replace(replace(name, '[^A-Za-z0-9_]+', '_'), '^_|_$', '');

_suites(p, origin) -> (
    _import_suites();
    y = origin:1;
    entity_origin = [origin:0 + 8, y, origin:2];
    inventory_origin = [origin:0 + 16, y, origin:2];
    auxiliary_origin = [origin:0 + 24, y, origin:2];
    [
        ['arguments', _() -> argument_tests()],
        ['language', _() -> language_tests()],
        ['world', _(outer(origin)) -> world_tests(origin)],
        ['entities', _(outer(p), outer(entity_origin)) -> entity_tests(p, entity_origin)],
        ['player', _(outer(p), outer(entity_origin)) -> player_tests(p, entity_origin), true],
        ['inventory', _(outer(p), outer(inventory_origin)) -> inventory_tests(p, inventory_origin)],
        ['menus', _(outer(p), outer(entity_origin)) -> menu_tests(p, entity_origin), true],
        ['auxiliary', _(outer(p), outer(auxiliary_origin)) -> auxiliary_tests(p, auxiliary_origin)],
        ['shapes', _(outer(p)) -> shape_tests(p)]
    ]
);

_test_names() -> (
    names = [];
    for(_suites(null, [0, 0, 0]),
        for(call(_:1), names += _test_name(_:0))
    );
    names
);

// without a player, as outside of Minecraft, results are just printed
_report(p, message, level) -> if(p == null,
    print(message)
,
    task_dock(
        print(p, message);
        logger(level, message)
    )
);

// Cases are [name, function], or [name, function, true] for ones that need a player, which are skipped without one.
// Returns the counts of passed, failed and found cases, and of those skipped.
_run_suite(suite, p, wanted) -> (
    name = suite:0;
    collected = try([true, call(suite:1)], 'exception', [false, str(_), str(_trace)]);
    if(!collected:0,
        _report(p, '[tests] FAIL ' + name + ' setup: ' + collected:1 + ' ' + collected:2, 'warn');
        return([0, 1, 0])
    );
    cases = collected:1;
    if(type(cases) != 'list',
        _report(p, '[tests] FAIL ' + name + ' setup: expected a list of cases', 'warn');
        return([0, 1, 0])
    );
    if(wanted != null,
        cases = filter(cases,
            type(_) == 'list' && length(_) >= 2 && _test_name(_:0) == wanted);
        if(length(cases) == 0, return([0, 0, 0]));
        _report(p, '[tests] Running destructive Scarpet test: ' + wanted, 'info')
    );

    passed = 0;
    failed = 0;
    skipped = 0;
    for(cases,
        test_case = _;
        if(type(test_case) != 'list' || length(test_case) < 2 || length(test_case) > 3 || type(test_case:1) != 'function',
            failed += 1;
            _report(p, '[tests] FAIL ' + name + ': invalid test case', 'warn')
        , p == null && length(test_case) == 3 && test_case:2,
            skipped += 1
        ,
            test_name = _test_name(test_case:0);
            result = try([true, call(test_case:1)], 'exception', [false, str(_), str(_trace)]);
            if(!result:0,
                failed += 1;
                _report(p, '[tests] FAIL ' + name + ' / ' + test_name + ': ' + result:1 + ' ' + result:2, 'warn')
            , !result:1,
                failed += 1;
                _report(p, '[tests] FAIL ' + name + ' / ' + test_name + ': returned ' + str(result:1), 'warn')
            ,
                // print('PASS: ' + test_case:0);
                passed += 1
            )
        )
    );
    _report(p, '[tests] ' + name + ': ' + passed + ' passed, ' + failed + ' failed' +
        if(skipped > 0, ', ' + skipped + ' skipped without a player', ''), 'info');
    [passed, failed, length(cases), skipped]
);

_finish_tests(p, wanted, passed, failed, found) -> (
    if(wanted != null && found == 0,
        _report(p, '[tests] Unknown test: ' + wanted, 'warn');
        return(0)
    );
    _report(p, '[tests] ' + passed + ' passed, ' + failed + ' failed', 'info');
    if(failed == 0, 1, 0)
);

_execute_tests(p, wanted, suites, totals) -> (
    passed = totals:0;
    failed = totals:1;
    found = totals:2;
    for(suites,
        if(wanted == null || found == 0,
            counts = _run_suite(_, p, wanted);
            passed += counts:0;
            failed += counts:1;
            found += counts:2
        )
    );
    _finish_tests(p, wanted, passed, failed, found)
);

_run_tests(wanted) -> (
    p = player();
    command = if(wanted == null, 'runall', 'run');
    if(p == null,
        print('[tests] /tests ' + command + ' must be invoked by a player');
        return(0)
    );
    if(query(p, 'permission_level') < 2,
        _report(p, '[tests] /tests ' + command + ' requires an operator', 'warn');
        return(0)
    );
    if(current_dimension() != 'overworld',
        _report(p, '[tests] Run the tests in a disposable overworld', 'warn');
        return(0)
    );
    if(type(global_test_task) == 'task' && !task_completed(global_test_task),
        _report(p, '[tests] A test run is already in progress', 'warn');
        return(0)
    );

    location = pos(p);
    y = min(system_info('world_top') - 8,
        max(system_info('world_bottom') + 8, floor(location:1) + 4));
    origin = [floor(location:0) + 12, y, floor(location:2) + 12];

    if(wanted == null, _report(p, '[tests] Running destructive Scarpet tests', 'info'));
    passed = 0;
    failed = 0;
    found = 0;
    deferred = [];
    for(_suites(p, origin),
        if(wanted == null || found == 0,
            if(length(_) > 2 && _:2,
                put(deferred, null, _)
            ,
                counts = _run_suite(_, p, wanted);
                passed += counts:0;
                failed += counts:1;
                found += counts:2
            )
        )
    );
    if(wanted != null && found > 0, deferred = []);
    if(length(deferred) == 0,
        _finish_tests(p, wanted, passed, failed, found)
    ,
        global_test_task = task_thread('scarpet_test_runner', '_execute_tests', p, wanted, deferred, [passed, failed, found]);
        1
    )
);

__on_close() -> (_import_suites(); menu_tests_cleanup(); player_tests_cleanup());

runall() -> (schedule(1, '_run_tests', null); 1);
run_test(name) -> (schedule(1, '_run_tests', name); 1);

// Runs only the suites that don't need Minecraft, so they also work outside of it:
// scarpet tests.sc --invoke run_vanilla_tests
// Returns the number of passed tests, and throws if any failed so the runner exits with an error.
run_vanilla_tests() -> (
    import('tests_language', 'language_tests');
    counts = _run_suite(['language', _() -> language_tests()], null, null);
    if(counts:1 > 0, throw(counts:1 + ' vanilla tests failed'));
    counts:0
);
// Runs the suites that don't need a player, around the world spawn.
// Returns the exit status for a server this app controls: 0 if all tests passed.
_run_headless_tests() -> (
    spawn = system_info('world_spawn_point');
    y = min(system_info('world_top') - 8, max(system_info('world_bottom') + 8, spawn:1 + 4));
    origin = [spawn:0 + 12, y, spawn:2 + 12];
    headless = ['arguments', 'language', 'world'];
    passed = 0;
    failed = 0;
    skipped = 0;
    skipped_suites = [];
    for(_suites(null, origin),
        if((headless ~ (_:0)) != null,
            counts = _run_suite(_, null, null);
            passed += counts:0;
            failed += counts:1;
            skipped += counts:3
        ,
            skipped_suites += _:0
        )
    );
    _report(null, '[tests] ' + passed + ' passed, ' + failed + ' failed; without a player, ' + skipped +
        ' tests and the ' + join(', ', skipped_suites) + ' suites were skipped', 'info');
    if(failed == 0, 0, 1)
);

// as the controller app of a server, the tests run on its first tick
if(system_info('app_controls_server'),
    global_headless_finished = false;
    schedule(0, _() -> (
        // errors that scripts can't catch end the run without its exit(), which this then does on the next tick
        schedule(1, _() -> if(!global_headless_finished, exit('The tests ended with an error, see above')));
        status = _run_headless_tests();
        global_headless_finished = true;
        exit(status)
    ))
);