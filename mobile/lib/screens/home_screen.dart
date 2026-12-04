import 'dart:async';

import 'package:flutter/material.dart';

import '../auth/auth_controller.dart';
import '../media/profile_photo.dart';
import '../widgets/profile_header.dart';
import '../widgets/profile_stats.dart';
import '../widgets/video_feed.dart';
import '../widgets/video_grid.dart';
import 'edit_profile_screen.dart';
import 'inbox_tab.dart';
import 'settings_screen.dart';
import 'search_tab.dart';
import 'upload_screen.dart';

/// The signed-in app: Home, Search and Profile tabs along the bottom.
class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key, required this.controller});

  final AuthController controller;

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _tab = 0;
  bool _followingFeed = false;
  Timer? _unreadPoll;

  static const _titles = ['Dreamex', 'Search', 'Inbox', 'Profile'];

  @override
  void initState() {
    super.initState();
    // Keep the Inbox badge fresh while the app is open.
    if (widget.controller.token != null) {
      widget.controller.refreshUnread();
      _unreadPoll = Timer.periodic(const Duration(seconds: 30), (_) => widget.controller.refreshUnread());
    }
  }

  @override
  void dispose() {
    _unreadPoll?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final controller = widget.controller;
    return Scaffold(
      appBar: AppBar(
        title: _tab == 0
            ? SegmentedButton<bool>(
                showSelectedIcon: false,
                segments: const [
                  ButtonSegment(value: false, label: Text('For you')),
                  ButtonSegment(value: true, label: Text('Following')),
                ],
                selected: {_followingFeed},
                onSelectionChanged: (v) => setState(() => _followingFeed = v.first),
              )
            : Text(_titles[_tab]),
        actions: [
          if (_tab == 3)
            IconButton(
              tooltip: 'Settings',
              icon: const Icon(Icons.settings),
              onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(
                builder: (_) => SettingsScreen(controller: controller),
              )),
            )
          else
            IconButton(
              tooltip: 'Log out',
              icon: const Icon(Icons.logout),
              onPressed: controller.logout,
            ),
        ],
      ),
      body: IndexedStack(
        index: _tab,
        children: [
          VideoFeed(
            controller: controller,
            active: _tab == 0,
            following: _followingFeed,
            version: controller.videosVersion,
          ),
          SearchTab(controller: controller),
          InboxTab(controller: controller, active: _tab == 2),
          _MyProfileTab(controller: controller),
        ],
      ),
      floatingActionButton: FloatingActionButton(
        tooltip: 'Upload video',
        onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(
          builder: (_) => UploadScreen(controller: controller),
        )),
        child: const Icon(Icons.add),
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _tab,
        onDestinationSelected: (index) => setState(() => _tab = index),
        destinations: [
          const NavigationDestination(icon: Icon(Icons.home_outlined), selectedIcon: Icon(Icons.home), label: 'Home'),
          const NavigationDestination(icon: Icon(Icons.search), label: 'Search'),
          NavigationDestination(
            icon: Badge(
              isLabelVisible: controller.unreadTotal > 0,
              label: Text('${controller.unreadTotal}'),
              child: const Icon(Icons.inbox_outlined),
            ),
            selectedIcon: const Icon(Icons.inbox),
            label: 'Inbox',
          ),
          const NavigationDestination(icon: Icon(Icons.person_outline), selectedIcon: Icon(Icons.person), label: 'Profile'),
        ],
      ),
    );
  }
}

class _MyProfileTab extends StatelessWidget {
  const _MyProfileTab({required this.controller});

  final AuthController controller;

  @override
  Widget build(BuildContext context) {
    final user = controller.user;
    if (user == null) return const SizedBox.shrink();
    return ListView(
      padding: const EdgeInsets.all(24),
      children: [
        ProfileHeader(
          user: user,
          onAvatarTap: () => changeProfilePhoto(context, controller),
        ),
        if (user.email != null) ...[
          const SizedBox(height: 8),
          Text(user.email!,
              textAlign: TextAlign.center, style: Theme.of(context).textTheme.bodySmall),
        ],
        const SizedBox(height: 20),
        ProfileStats(
          controller: controller,
          username: user.username,
          version: controller.videosVersion,
        ),
        const SizedBox(height: 20),
        FilledButton.tonalIcon(
          icon: const Icon(Icons.edit),
          label: const Text('Edit profile'),
          onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(
            builder: (_) => EditProfileScreen(controller: controller),
          )),
        ),
        const SizedBox(height: 24),
        VideoGrid(
          controller: controller,
          username: user.username,
          version: controller.videosVersion,
        ),
        const SizedBox(height: 80),
      ],
    );
  }
}
