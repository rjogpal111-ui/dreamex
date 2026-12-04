import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/inbox.dart';
import '../widgets/profile_header.dart';
import 'chat_screen.dart';
import 'user_profile_screen.dart';
import 'video_player_screen.dart';

/// Activity (likes, comments, follows) and Messages.
class InboxTab extends StatefulWidget {
  const InboxTab({super.key, required this.controller, required this.active});

  final AuthController controller;

  /// True while this tab is on screen; it reloads each time it becomes visible.
  final bool active;

  @override
  State<InboxTab> createState() => _InboxTabState();
}

class _InboxTabState extends State<InboxTab> {
  bool _showMessages = false;
  List<AppNotification>? _activity;
  List<Conversation>? _conversations;
  String? _error;

  @override
  void didUpdateWidget(InboxTab oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.active && !oldWidget.active) _load();
  }

  Future<void> _load() async {
    final token = widget.controller.token;
    if (token == null) return;
    final api = widget.controller.api;
    try {
      if (_showMessages) {
        final conversations = await api.conversations(token);
        if (mounted) setState(() => _conversations = conversations);
      } else {
        final activity = await api.notifications(token);
        if (mounted) setState(() => _activity = activity);
        if (activity.any((n) => !n.read)) await api.markNotificationsRead(token);
      }
      if (mounted) setState(() => _error = null);
      await widget.controller.refreshUnread();
    } on ApiException catch (e) {
      if (mounted) setState(() => _error = e.message);
    }
  }

  Future<void> _openNotification(AppNotification n) async {
    final token = widget.controller.token;
    final navigator = Navigator.of(context);
    final messenger = ScaffoldMessenger.of(context);
    final videoId = n.videoId;
    if (token == null) return;
    if (videoId == null) {
      navigator.push(MaterialPageRoute<void>(
        builder: (_) => UserProfileScreen(controller: widget.controller, username: n.actor.username),
      ));
      return;
    }
    try {
      final video = await widget.controller.api.video(token, videoId);
      navigator.push(MaterialPageRoute<void>(
        builder: (_) =>
            VideoPlayerScreen(controller: widget.controller, videos: [video], initialIndex: 0),
      ));
    } on ApiException catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(e.message)));
    }
  }

  Future<void> _openChat(Conversation c) async {
    await Navigator.of(context).push(MaterialPageRoute<void>(
      builder: (_) => ChatScreen(controller: widget.controller, other: c.withUser),
    ));
    _load();
  }

  Widget _activityList() {
    final items = _activity;
    if (items == null) return const Center(child: CircularProgressIndicator());
    if (items.isEmpty) {
      return const Center(child: Text('No activity yet.\nLikes, comments and new followers show up here.',
          textAlign: TextAlign.center));
    }
    return ListView.builder(
      itemCount: items.length,
      itemBuilder: (context, index) {
        final n = items[index];
        final thumb = n.thumbnailUrl;
        return ListTile(
          tileColor: n.read ? null : Theme.of(context).colorScheme.primary.withValues(alpha: 0.08),
          leading: UserAvatar(user: n.actor),
          title: Text.rich(TextSpan(children: [
            TextSpan(text: '@${n.actor.username} ', style: const TextStyle(fontWeight: FontWeight.bold)),
            TextSpan(text: n.sentence),
          ]), maxLines: 2, overflow: TextOverflow.ellipsis),
          trailing: thumb == null
              ? null
              : ClipRRect(
                  borderRadius: BorderRadius.circular(4),
                  child: Image.network(thumb, width: 40, height: 64, fit: BoxFit.cover,
                      errorBuilder: (context, error, stack) => const SizedBox(width: 40)),
                ),
          onTap: () => _openNotification(n),
        );
      },
    );
  }

  Widget _messageList() {
    final items = _conversations;
    if (items == null) return const Center(child: CircularProgressIndicator());
    if (items.isEmpty) {
      return const Center(child: Text('No messages yet.\nOpen someone\'s profile and tap Message.',
          textAlign: TextAlign.center));
    }
    return ListView.builder(
      itemCount: items.length,
      itemBuilder: (context, index) {
        final c = items[index];
        return ListTile(
          leading: UserAvatar(user: c.withUser),
          title: Text(c.withUser.name,
              style: TextStyle(fontWeight: c.unreadCount > 0 ? FontWeight.bold : FontWeight.normal)),
          subtitle: Text('${c.lastFromMe ? 'You: ' : ''}${c.lastMessage}',
              maxLines: 1, overflow: TextOverflow.ellipsis),
          trailing: c.unreadCount > 0 ? Badge(label: Text('${c.unreadCount}')) : null,
          onTap: () => _openChat(c),
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    final c = widget.controller;
    return Column(children: [
      Padding(
        padding: const EdgeInsets.all(12),
        child: SegmentedButton<bool>(
          showSelectedIcon: false,
          segments: [
            ButtonSegment(
              value: false,
              label: Badge(
                isLabelVisible: c.unreadNotifications > 0,
                label: Text('${c.unreadNotifications}'),
                child: const Padding(padding: EdgeInsets.only(right: 8), child: Text('Activity')),
              ),
            ),
            ButtonSegment(
              value: true,
              label: Badge(
                isLabelVisible: c.unreadMessages > 0,
                label: Text('${c.unreadMessages}'),
                child: const Padding(padding: EdgeInsets.only(right: 8), child: Text('Messages')),
              ),
            ),
          ],
          selected: {_showMessages},
          onSelectionChanged: (v) {
            setState(() => _showMessages = v.first);
            _load();
          },
        ),
      ),
      if (_error != null)
        Padding(padding: const EdgeInsets.all(8), child: Text(_error!)),
      Expanded(
        child: RefreshIndicator(
          onRefresh: _load,
          child: c.token == null
              ? ListView(children: const [SizedBox(height: 120), Center(child: Text('Nothing here yet'))])
              : (_showMessages ? _messageList() : _activityList()),
        ),
      ),
    ]);
  }
}
