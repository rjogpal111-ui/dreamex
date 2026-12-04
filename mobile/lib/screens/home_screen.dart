import 'package:flutter/material.dart';

import '../auth/auth_controller.dart';

class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key, required this.controller});

  final AuthController controller;

  @override
  Widget build(BuildContext context) {
    final user = controller.user;
    final theme = Theme.of(context);
    final name = user?.name ?? '';
    return Scaffold(
      appBar: AppBar(
        title: const Text('Dreamex'),
        actions: [
          IconButton(
            tooltip: 'Log out',
            icon: const Icon(Icons.logout),
            onPressed: controller.logout,
          ),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.all(24),
        children: [
          CircleAvatar(
            radius: 40,
            child: Text(name.isEmpty ? '?' : name[0].toUpperCase(),
                style: theme.textTheme.headlineMedium),
          ),
          const SizedBox(height: 16),
          Text('Welcome, $name',
              textAlign: TextAlign.center, style: theme.textTheme.headlineSmall),
          if (user != null) ...[
            const SizedBox(height: 4),
            Text('@${user.username}', textAlign: TextAlign.center),
            Text(user.email,
                textAlign: TextAlign.center, style: theme.textTheme.bodySmall),
          ],
          const SizedBox(height: 32),
          const Card(
            child: ListTile(
              leading: Icon(Icons.play_circle_outline),
              title: Text('Videos are coming soon'),
              subtitle: Text('Your feed will appear here.'),
            ),
          ),
        ],
      ),
    );
  }
}
