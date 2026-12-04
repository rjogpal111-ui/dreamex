import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/profile_details.dart';
import '../screens/chat_screen.dart';

/// Followers / following / videos counts, plus a Follow button on other people's profiles.
class ProfileStats extends StatefulWidget {
  const ProfileStats({super.key, required this.controller, required this.username, this.version = 0});

  final AuthController controller;
  final String username;

  /// Change this number to reload the counts.
  final int version;

  @override
  State<ProfileStats> createState() => _ProfileStatsState();
}

class _ProfileStatsState extends State<ProfileStats> {
  ProfileDetails? _details;
  int _followers = 0;
  bool _following = false;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void didUpdateWidget(ProfileStats oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.version != widget.version || oldWidget.username != widget.username) _load();
  }

  Future<void> _load() async {
    final token = widget.controller.token;
    if (token == null) return;
    try {
      final details = await widget.controller.api.profileDetails(token, widget.username);
      if (!mounted) return;
      setState(() {
        _details = details;
        _followers = details.followerCount;
        _following = details.followedByMe;
      });
    } on ApiException {
      // Counts are extra; the profile still works without them.
    }
  }

  Future<void> _toggleFollow() async {
    final token = widget.controller.token;
    if (token == null || _busy) return;
    final wanted = !_following;
    setState(() => _busy = true);
    try {
      final count = await widget.controller.api.setFollowing(token, widget.username, wanted);
      if (mounted) {
        setState(() {
          _following = wanted;
          _followers = count;
        });
      }
    } on ApiException catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Widget _count(String label, int value) {
    final theme = Theme.of(context);
    return Column(children: [
      Text('$value', style: theme.textTheme.titleLarge),
      Text(label, style: theme.textTheme.bodySmall),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final details = _details;
    if (details == null) return const SizedBox(height: 56);
    return Column(children: [
      Row(
        mainAxisAlignment: MainAxisAlignment.spaceEvenly,
        children: [
          _count('Followers', _followers),
          _count('Following', details.followingCount),
          _count('Videos', details.videoCount),
        ],
      ),
      if (!details.me) ...[
        const SizedBox(height: 16),
        Row(mainAxisAlignment: MainAxisAlignment.center, children: [
          SizedBox(
            width: 140,
            child: _following
                ? OutlinedButton(onPressed: _busy ? null : _toggleFollow, child: const Text('Following'))
                : FilledButton(onPressed: _busy ? null : _toggleFollow, child: const Text('Follow')),
          ),
          const SizedBox(width: 12),
          SizedBox(
            width: 140,
            child: OutlinedButton.icon(
              icon: const Icon(Icons.mail_outline, size: 18),
              label: const Text('Message'),
              onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(
                builder: (_) => ChatScreen(controller: widget.controller, other: details.user),
              )),
            ),
          ),
        ]),
      ],
    ]);
  }
}
