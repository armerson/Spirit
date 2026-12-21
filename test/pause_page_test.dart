import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:quitter/l10n/generated/app_localizations.dart';
import 'package:quitter/pause_apps.dart';
import 'package:quitter/pause_page.dart';
import 'package:shared_preferences/shared_preferences.dart';

class _FakePlatform extends PausePlatform {
  bool enabled;
  int settingsOpened = 0;

  _FakePlatform({this.enabled = false});

  @override
  Future<bool> isEnabled() async => enabled;

  @override
  Future<void> openAccessibilitySettings() async => settingsOpened++;

  @override
  Future<List<PauseApp>> installedApps() async => const [
    PauseApp(package: 'com.twitter.android', name: 'X'),
    PauseApp(package: 'maps', name: 'Maps'),
  ];
}

void main() {
  setUp(() => SharedPreferences.setMockInitialValues({}));

  Future<void> pumpPage(WidgetTester tester, PausePlatform platform) async {
    tester.view.physicalSize = const Size(1080, 2400);
    tester.view.devicePixelRatio = 2.5;
    addTearDown(tester.view.reset);
    await tester.pumpWidget(
      MaterialApp(
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        supportedLocales: AppLocalizations.supportedLocales,
        home: PausePage(platform: platform),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets('choosing an app saves it for the pause service', (tester) async {
    await pumpPage(tester, _FakePlatform(enabled: true));
    final x = find.byKey(const ValueKey('com.twitter.android'));

    await tester.tap(x);
    await tester.pumpAndSettle();

    final prefs = await SharedPreferences.getInstance();
    expect(prefs.getString(pauseAppsKey), '["com.twitter.android"]');
    expect(tester.widget<SwitchListTile>(x).value, isTrue);

    await tester.tap(x);
    await tester.pumpAndSettle();
    expect(await loadPausedApps(), isEmpty);
  });

  testWidgets('shows how to turn the pause on, then notices it is on', (
    tester,
  ) async {
    final platform = _FakePlatform();
    await pumpPage(tester, platform);
    expect(find.text('The pause is off'), findsOneWidget);

    await tester.tap(find.byType(FilledButton));
    expect(platform.settingsOpened, 1);

    platform.enabled = true;
    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.inactive);
    tester.binding.handleAppLifecycleStateChanged(AppLifecycleState.resumed);
    await tester.pumpAndSettle();
    expect(find.text('The pause is on'), findsOneWidget);
  });

  testWidgets('search narrows the list', (tester) async {
    await pumpPage(tester, _FakePlatform(enabled: true));
    await tester.enterText(find.byType(TextField), 'map');
    await tester.pumpAndSettle();
    expect(find.text('Maps'), findsOneWidget);
    expect(find.text('X'), findsNothing);
  });

  test('unreadable saved apps are treated as none', () async {
    SharedPreferences.setMockInitialValues({pauseAppsKey: 'nope'});
    expect(await loadPausedApps(), isEmpty);
  });
}
