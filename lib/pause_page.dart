import 'package:flutter/material.dart';
import 'package:quitter/l10n/generated/app_localizations.dart';
import 'package:quitter/pause_apps.dart';

/// Where the user chooses apps to pause before, and turns the pause on.
class PausePage extends StatefulWidget {
  final PausePlatform platform;

  const PausePage({super.key, this.platform = const PausePlatform()});

  @override
  State<PausePage> createState() => _PausePageState();
}

class _PausePageState extends State<PausePage> with WidgetsBindingObserver {
  bool? _enabled;
  List<PauseApp>? _apps;
  bool _failed = false;
  Set<String> _paused = {};
  String _query = '';

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refreshEnabled();
    _loadApps();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _refreshEnabled();
  }

  Future<void> _refreshEnabled() async {
    final enabled = await widget.platform.isEnabled();
    if (mounted) setState(() => _enabled = enabled);
  }

  Future<void> _loadApps() async {
    try {
      final paused = await loadPausedApps();
      final apps = await widget.platform.installedApps();
      if (!mounted) return;
      setState(() {
        _paused = paused;
        _apps = apps;
      });
    } catch (_) {
      if (mounted) setState(() => _failed = true);
    }
  }

  void _toggle(PauseApp app, bool pause) {
    setState(() {
      _paused = pause
          ? {..._paused, app.package}
          : _paused.difference({app.package});
    });
    savePausedApps(_paused);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    final apps = _apps;
    final query = _query.trim().toLowerCase();
    final shown = [
      for (final app in apps ?? const <PauseApp>[])
        if (app.name.toLowerCase().contains(query)) app,
    ];

    return Scaffold(
      appBar: AppBar(title: Text(l10n.pauseTitle)),
      body: SafeArea(
        child: CustomScrollView(
          slivers: [
            SliverPadding(
              padding: const EdgeInsets.all(16),
              sliver: SliverList.list(
                children: [
                  Text(l10n.pauseIntro),
                  const SizedBox(height: 16),
                  if (_enabled != null)
                    _StatusCard(enabled: _enabled!, platform: widget.platform),
                  Align(
                    alignment: Alignment.centerLeft,
                    child: TextButton.icon(
                      onPressed: widget.platform.preview,
                      icon: const Icon(Icons.visibility_outlined),
                      label: Text(l10n.pausePreview),
                    ),
                  ),
                  const SizedBox(height: 8),
                  Text(
                    l10n.pauseChooseApps,
                    style: Theme.of(context).textTheme.titleMedium,
                  ),
                  const SizedBox(height: 8),
                  TextField(
                    decoration: InputDecoration(
                      prefixIcon: const Icon(Icons.search),
                      hintText: l10n.pauseSearch,
                      border: const OutlineInputBorder(),
                    ),
                    onChanged: (value) => setState(() => _query = value),
                  ),
                ],
              ),
            ),
            if (_failed)
              SliverToBoxAdapter(
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Text(l10n.pauseAppsFailed),
                ),
              )
            else if (apps == null)
              const SliverToBoxAdapter(
                child: Center(child: CircularProgressIndicator()),
              )
            else
              SliverList.builder(
                itemCount: shown.length,
                itemBuilder: (context, index) {
                  final app = shown[index];
                  return SwitchListTile(
                    key: ValueKey(app.package),
                    secondary: app.icon == null
                        ? const Icon(Icons.apps, size: 40)
                        : Image.memory(app.icon!, width: 40, height: 40),
                    title: Text(app.name),
                    value: _paused.contains(app.package),
                    onChanged: (value) => _toggle(app, value),
                  );
                },
              ),
          ],
        ),
      ),
    );
  }
}

class _StatusCard extends StatelessWidget {
  final bool enabled;
  final PausePlatform platform;

  const _StatusCard({required this.enabled, required this.platform});

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context)!;
    if (enabled) {
      return Card(
        child: ListTile(
          leading: const Icon(Icons.check_circle_outline),
          title: Text(l10n.pauseOn),
          subtitle: Text(l10n.pauseOnSubtitle),
          onTap: platform.openAccessibilitySettings,
        ),
      );
    }
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(l10n.pauseOff, style: Theme.of(context).textTheme.titleMedium),
            const SizedBox(height: 8),
            Text(l10n.pausePermission),
            const SizedBox(height: 12),
            FilledButton(
              onPressed: platform.openAccessibilitySettings,
              child: Text(l10n.pauseOpenSettings),
            ),
            const SizedBox(height: 12),
            Text(
              l10n.pauseRestricted,
              style: Theme.of(context).textTheme.bodySmall,
            ),
            TextButton(
              onPressed: platform.openAppInfo,
              child: Text(l10n.pauseOpenAppInfo),
            ),
          ],
        ),
      ),
    );
  }
}
