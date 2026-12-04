import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/video.dart';
import 'comments_sheet.dart';
import 'report_dialog.dart';

/// Heart and comment buttons with counts, stacked on the right of a video.
class VideoActions extends StatefulWidget {
  const VideoActions({super.key, required this.controller, required this.video});

  final AuthController controller;
  final Video video;

  @override
  State<VideoActions> createState() => _VideoActionsState();
}

class _VideoActionsState extends State<VideoActions> {
  late bool _liked = widget.video.likedByMe;
  late int _likes = widget.video.likeCount;
  late int _comments = widget.video.commentCount;
  bool _busy = false;

  /// Changes the heart at once, then asks the server; puts it back if that fails.
  Future<void> _toggleLike() async {
    final token = widget.controller.token;
    if (token == null || _busy) return;
    final wanted = !_liked;
    setState(() {
      _busy = true;
      _liked = wanted;
      _likes += wanted ? 1 : -1;
    });
    try {
      final count = await widget.controller.api.setLiked(token, widget.video.id, wanted);
      if (mounted) setState(() => _likes = count);
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _liked = !wanted;
        _likes += wanted ? -1 : 1;
      });
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  void _openComments() {
    showCommentsSheet(
      context,
      controller: widget.controller,
      video: widget.video,
      onCountChanged: (change) {
        if (mounted) setState(() => _comments += change);
      },
    );
  }

  Widget _button({required IconData icon, required Color color, required int count,
      required String tooltip, required VoidCallback onTap}) {
    return Column(mainAxisSize: MainAxisSize.min, children: [
      IconButton(
        tooltip: tooltip,
        iconSize: 34,
        onPressed: onTap,
        icon: Icon(icon, color: color, shadows: const [Shadow(blurRadius: 6)]),
      ),
      Text('$count',
          style: const TextStyle(color: Colors.white, shadows: [Shadow(blurRadius: 6)])),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    return Column(mainAxisSize: MainAxisSize.min, children: [
      _button(
        icon: _liked ? Icons.favorite : Icons.favorite_border,
        color: _liked ? Colors.redAccent : Colors.white,
        count: _likes,
        tooltip: _liked ? 'Unlike' : 'Like',
        onTap: _toggleLike,
      ),
      const SizedBox(height: 12),
      _button(
        icon: Icons.chat_bubble_outline,
        color: Colors.white,
        count: _comments,
        tooltip: 'Comments',
        onTap: _openComments,
      ),
      if (widget.video.author.id != widget.controller.user?.id) ...[
        const SizedBox(height: 8),
        IconButton(
          tooltip: 'Report video',
          icon: const Icon(Icons.flag_outlined, color: Colors.white, shadows: [Shadow(blurRadius: 6)]),
          onPressed: () =>
              showReportDialog(context, controller: widget.controller, videoId: widget.video.id),
        ),
      ],
    ]);
  }
}
