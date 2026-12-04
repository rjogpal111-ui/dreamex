import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/user.dart';
import '../widgets/profile_header.dart';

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
    _load();
  }

  Future<void> _load() async {
    final token = widget.controller.token;
    if (token == null) return;
    setState(() => _error = null);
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
          OutlinedButton(onPressed: _load, child: const Text('Try again')),
        ]),
      );
    } else if (user == null) {
      body = const Center(child: CircularProgressIndicator());
    } else {
      body = ListView(
        padding: const EdgeInsets.all(24),
        children: [
          ProfileHeader(user: user),
          const SizedBox(height: 32),
          const Card(
            child: ListTile(
              leading: Icon(Icons.video_library_outlined),
              title: Text('No videos yet'),
            ),
          ),
        ],
      );
    }
    return Scaffold(
      appBar: AppBar(title: Text('@${widget.username}')),
      body: body,
    );
  }
}
