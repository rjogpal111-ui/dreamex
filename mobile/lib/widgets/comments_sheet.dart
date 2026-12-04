import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/comment.dart';
import '../models/video.dart';
import 'profile_header.dart';

/// Bottom sheet listing a video's comments with a box to write one.
/// [onCountChanged] gets +1 or -1 when a comment is added or deleted.
Future<void> showCommentsSheet(
  BuildContext context, {
  required AuthController controller,
  required Video video,
  required void Function(int change) onCountChanged,
}) {
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    builder: (_) => Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.of(context).viewInsets.bottom),
      child: SizedBox(
        height: MediaQuery.of(context).size.height * 0.7,
        child: _CommentsPanel(controller: controller, video: video, onCountChanged: onCountChanged),
      ),
    ),
  );
}

class _CommentsPanel extends StatefulWidget {
  const _CommentsPanel({required this.controller, required this.video, required this.onCountChanged});

  final AuthController controller;
  final Video video;
  final void Function(int change) onCountChanged;

  @override
  State<_CommentsPanel> createState() => _CommentsPanelState();
}

class _CommentsPanelState extends State<_CommentsPanel> {
  final _text = TextEditingController();
  List<Comment>? _comments;
  String? _error;
  bool _sending = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _text.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final token = widget.controller.token;
    if (token == null) return;
    try {
      final comments = await widget.controller.api.comments(token, widget.video.id);
      if (mounted) setState(() => _comments = comments);
    } on ApiException catch (e) {
      if (mounted) setState(() => _error = e.message);
    }
  }

  Future<void> _send() async {
    final token = widget.controller.token;
    final text = _text.text.trim();
    if (token == null || text.isEmpty) return;
    setState(() => _sending = true);
    try {
      final comment = await widget.controller.api.addComment(token, widget.video.id, text);
      _text.clear();
      widget.onCountChanged(1);
      if (mounted) setState(() => _comments = [comment, ...?_comments]);
    } on ApiException catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
      }
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  bool _canDelete(Comment comment) {
    final myId = widget.controller.user?.id;
    return myId != null && (comment.author.id == myId || widget.video.author.id == myId);
  }

  Future<void> _delete(Comment comment) async {
    final token = widget.controller.token;
    if (token == null) return;
    final messenger = ScaffoldMessenger.of(context);
    try {
      await widget.controller.api.deleteComment(token, comment.id);
      widget.onCountChanged(-1);
      if (mounted) setState(() => _comments = _comments?.where((c) => c.id != comment.id).toList());
    } on ApiException catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(e.message)));
    }
  }

  @override
  Widget build(BuildContext context) {
    final comments = _comments;
    Widget list;
    if (_error != null) {
      list = Center(child: Text(_error!));
    } else if (comments == null) {
      list = const Center(child: CircularProgressIndicator());
    } else if (comments.isEmpty) {
      list = const Center(child: Text('No comments yet. Be the first!'));
    } else {
      list = ListView.builder(
        itemCount: comments.length,
        itemBuilder: (context, index) {
          final c = comments[index];
          return ListTile(
            leading: UserAvatar(user: c.author, radius: 18),
            title: Text('@${c.author.username}', style: Theme.of(context).textTheme.labelLarge),
            subtitle: Text(c.body),
            trailing: _canDelete(c)
                ? IconButton(
                    tooltip: 'Delete comment',
                    icon: const Icon(Icons.delete_outline),
                    onPressed: () => _delete(c),
                  )
                : null,
          );
        },
      );
    }
    return Column(
      children: [
        const SizedBox(height: 12),
        Text('Comments', style: Theme.of(context).textTheme.titleMedium),
        const Divider(),
        Expanded(child: list),
        const Divider(height: 1),
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 8, 8, 8),
          child: Row(children: [
            Expanded(
              child: TextField(
                controller: _text,
                maxLength: 500,
                minLines: 1,
                maxLines: 3,
                textInputAction: TextInputAction.send,
                onSubmitted: (_) => _send(),
                decoration: const InputDecoration(
                  hintText: 'Add a comment...',
                  counterText: '',
                  border: OutlineInputBorder(),
                  isDense: true,
                ),
              ),
            ),
            IconButton(
              tooltip: 'Send',
              onPressed: _sending ? null : _send,
              icon: const Icon(Icons.send),
            ),
          ]),
        ),
      ],
    );
  }
}
