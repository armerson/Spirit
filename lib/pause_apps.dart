import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:shared_preferences/shared_preferences.dart';

/// Read by `PauseService.kt`, so keep the key and JSON list format in step.
const pauseAppsKey = 'pause_apps';

/// Apps shown first in the picker because they often carry unwanted content.
const commonPauseApps = {
  'com.twitter.android',
  'com.instagram.android',
  'com.reddit.frontpage',
  'com.zhiliaoapp.musically',
  'com.snapchat.android',
  'com.facebook.katana',
  'com.google.android.youtube',
  'com.tumblr',
  'org.telegram.messenger',
  'com.discord',
};

/// An installed app the user can choose to pause before.
class PauseApp {
  final String package;
  final String name;
  final Uint8List? icon;

  const PauseApp({required this.package, required this.name, this.icon});

  bool get isCommon => commonPauseApps.contains(package);
}

/// The packages the user chose to pause before.
Future<Set<String>> loadPausedApps() async {
  final prefs = await SharedPreferences.getInstance();
  final stored = prefs.get(pauseAppsKey);
  if (stored is! String) return {};
  try {
    final decoded = json.decode(stored);
    return decoded is List ? decoded.whereType<String>().toSet() : {};
  } on FormatException {
    return {};
  }
}

/// Saves [packages] where the Android pause service reads them.
Future<void> savePausedApps(Set<String> packages) async {
  final prefs = await SharedPreferences.getInstance();
  await prefs.setString(pauseAppsKey, json.encode(packages.toList()..sort()));
}

/// Talks to the Android side of the pause feature.
class PausePlatform {
  static const _channel = MethodChannel('spirit.pause');

  const PausePlatform();

  /// Whether the user has turned on Spirit's accessibility service.
  Future<bool> isEnabled() async =>
      await _channel.invokeMethod<bool>('isEnabled') ?? false;

  Future<void> openAccessibilitySettings() =>
      _channel.invokeMethod('openAccessibilitySettings');

  /// Opens Android's page for Spirit, where restricted settings are allowed.
  Future<void> openAppInfo() => _channel.invokeMethod('openAppInfo');

  /// Shows the pause screen without opening another app.
  Future<void> preview() => _channel.invokeMethod('preview');

  /// Every app that can be paused, common ones first, then by name.
  Future<List<PauseApp>> installedApps() async {
    final raw =
        await _channel.invokeListMethod<Map<dynamic, dynamic>>(
          'installedApps',
        ) ??
        const [];
    return [
      for (final app in raw)
        PauseApp(
          package: app['package'] as String,
          name: app['name'] as String,
          icon: app['icon'] as Uint8List?,
        ),
    ]..sort((a, b) {
      if (a.isCommon != b.isCommon) return a.isCommon ? -1 : 1;
      return a.name.toLowerCase().compareTo(b.name.toLowerCase());
    });
  }
}
