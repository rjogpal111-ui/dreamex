import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/user.dart';
import '../widgets/profile_header.dart';
import '../widgets/profile_stats.dart';
import '../widgets/video_grid.dart';

/// Someone else's public profile.
class UserProfileScreen extends StatefulWidget {
  const UserProfileScreen({super.key, required this.controller, required this.username});

  final AuthController controller;
  final String username;

  @override
  State<UserProfileScreen> createState() => _UserProfileScreenState();
}

class _UserProfileScreenState extends State<UserProfileScreen> {
  User? _user;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load(initial: true);
  }

  /// [initial] is true when called from initState, where setState is not allowed.
  Future<void> _load({bool initial = false}) async {
    final token = widget.controller.token;
    if (token == null) return;
    if (!initial) setState(() => _error = null);
    try {
      final user = await widget.controller.api.profile(token, widget.username);
      if (mounted) setState(() => _user = user);
    } on ApiException catch (e) {
      if (mounted) setState(() => _error = e.message);
    }
  }

  @override
  Widget build(BuildContext context) {
    final user = _user;
    final Widget body;
    if (_error != null) {
      body = Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Text(_error!),
          const SizedBox(height: 12),
          OutlinedButton(onPressed: () => _load(), child: const Text('Try again')),
        ]),
      );
    } else if (user == null) {
      body = const Center(child: CircularProgressIndicator());
    } else {
      body = ListView(
        padding: const EdgeInsets.all(24),
        children: [
          ProfileHeader(user: user),
          const SizedBox(height: 20),
          ProfileStats(controller: widget.controller, username: user.username),
          const SizedBox(height: 24),
          VideoGrid(controller: widget.controller, username: user.username),
        ],
      );
    }
    return Scaffold(
      appBar: AppBar(title: Text('@${widget.username}')),
      body: body,
    );
  }
}
