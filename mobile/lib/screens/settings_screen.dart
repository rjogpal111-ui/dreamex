import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import 'reports_screen.dart';

class SettingsScreen extends StatelessWidget {
  const SettingsScreen({super.key, required this.controller});

  final AuthController controller;

  Future<void> _changePassword(BuildContext context) async {
    final current = TextEditingController();
    final next = TextEditingController();
    final messenger = ScaffoldMessenger.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Change password'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          TextField(
              controller: current,
              obscureText: true,
              decoration: const InputDecoration(labelText: 'Current password')),
          const SizedBox(height: 8),
          TextField(
              controller: next,
              obscureText: true,
              decoration: const InputDecoration(labelText: 'New password (8+ characters)')),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.of(dialogContext).pop(false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.of(dialogContext).pop(true), child: const Text('Save')),
        ],
      ),
    );
    final token = controller.token;
    if (ok != true || token == null) return;
    try {
      await controller.api.changePassword(token, current.text, next.text);
      messenger.showSnackBar(const SnackBar(content: Text('Password changed')));
    } on ApiException catch (e) {
      final detail = e.fieldErrors['newPassword'];
      messenger.showSnackBar(
          SnackBar(content: Text(detail != null ? 'New password $detail' : e.message)));
    }
  }

  Future<void> _deleteAccount(BuildContext context) async {
    final password = TextEditingController();
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Delete your account?'),
        content: Column(mainAxisSize: MainAxisSize.min, children: [
          const Text('Your profile, videos, comments, likes, follows and messages will be deleted '
              'for good. This cannot be undone.'),
          const SizedBox(height: 12),
          TextField(
              controller: password,
              obscureText: true,
              decoration: const InputDecoration(labelText: 'Type your password to confirm')),
        ]),
        actions: [
          TextButton(onPressed: () => Navigator.of(dialogContext).pop(false), child: const Text('Cancel')),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: Theme.of(dialogContext).colorScheme.error),
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: const Text('Delete forever'),
          ),
        ],
      ),
    );
    final token = controller.token;
    if (ok != true || token == null) return;
    try {
      await controller.api.deleteAccount(token, password.text);
      navigator.popUntil((route) => route.isFirst);
      await controller.logout();
      messenger.showSnackBar(const SnackBar(content: Text('Your account was deleted')));
    } on ApiException catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(e.message)));
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Settings')),
      body: ListView(children: [
        if (controller.user?.isAdmin == true) ...[
          ListTile(
            leading: const Icon(Icons.shield_outlined),
            title: const Text('Review reports'),
            subtitle: const Text('Moderators only'),
            onTap: () => Navigator.of(context).push(
                MaterialPageRoute<void>(builder: (_) => ReportsScreen(controller: controller))),
          ),
          const Divider(),
        ],
        ListTile(
          leading: const Icon(Icons.lock_outline),
          title: const Text('Change password'),
          onTap: () => _changePassword(context),
        ),
        ListTile(
          leading: const Icon(Icons.logout),
          title: const Text('Log out'),
          onTap: () {
            Navigator.of(context).popUntil((route) => route.isFirst);
            controller.logout();
          },
        ),
        const Divider(),
        ListTile(
          leading: Icon(Icons.delete_forever, color: Theme.of(context).colorScheme.error),
          title: Text('Delete account', style: TextStyle(color: Theme.of(context).colorScheme.error)),
          subtitle: const Text('Removes everything you posted'),
          onTap: () => _deleteAccount(context),
        ),
        const Divider(),
        const ListTile(
          leading: Icon(Icons.info_outline),
          title: Text('Dreamex'),
          subtitle: Text('Version 0.1. Made by Raj Polymath.'),
        ),
      ]),
    );
  }
}
