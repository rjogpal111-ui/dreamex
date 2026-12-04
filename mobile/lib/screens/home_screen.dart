import 'package:flutter/material.dart';

import '../auth/auth_controller.dart';
import '../widgets/profile_header.dart';
import 'edit_profile_screen.dart';
import 'search_tab.dart';

/// The signed-in app: Home, Search and Profile tabs along the bottom.
class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key, required this.controller});

  final AuthController controller;

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  int _tab = 0;

  static const _titles = ['Dreamex', 'Search', 'Profile'];

  @override
  Widget build(BuildContext context) {
    final controller = widget.controller;
    return Scaffold(
      appBar: AppBar(
        title: Text(_titles[_tab]),
        actions: [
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
          _FeedTab(controller: controller),
          SearchTab(controller: controller),
          _MyProfileTab(controller: controller),
        ],
      ),
      bottomNavigationBar: NavigationBar(
        selectedIndex: _tab,
        onDestinationSelected: (index) => setState(() => _tab = index),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.home_outlined), selectedIcon: Icon(Icons.home), label: 'Home'),
          NavigationDestination(icon: Icon(Icons.search), label: 'Search'),
          NavigationDestination(icon: Icon(Icons.person_outline), selectedIcon: Icon(Icons.person), label: 'Profile'),
        ],
      ),
    );
  }
}

class _FeedTab extends StatelessWidget {
  const _FeedTab({required this.controller});

  final AuthController controller;

  @override
  Widget build(BuildContext context) {
    final name = controller.user?.name ?? '';
    return ListView(
      padding: const EdgeInsets.all(24),
      children: [
        Text('Welcome, $name',
            textAlign: TextAlign.center, style: Theme.of(context).textTheme.headlineSmall),
        const SizedBox(height: 24),
        const Card(
          child: ListTile(
            leading: Icon(Icons.play_circle_outline),
            title: Text('Videos are coming soon'),
            subtitle: Text('Your feed will appear here.'),
          ),
        ),
      ],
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
        ProfileHeader(user: user),
        if (user.email != null) ...[
          const SizedBox(height: 8),
          Text(user.email!,
              textAlign: TextAlign.center, style: Theme.of(context).textTheme.bodySmall),
        ],
        const SizedBox(height: 24),
        FilledButton.tonalIcon(
          icon: const Icon(Icons.edit),
          label: const Text('Edit profile'),
          onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(
            builder: (_) => EditProfileScreen(controller: controller),
          )),
        ),
      ],
    );
  }
}
