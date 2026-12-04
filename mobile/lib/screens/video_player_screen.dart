import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/video.dart';
import '../widgets/video_page.dart';

/// Full-screen player for a list of videos (e.g. one profile's), starting at [initialIndex].
class VideoPlayerScreen extends StatefulWidget {
  const VideoPlayerScreen({
    super.key,
    required this.controller,
    required this.videos,
    required this.initialIndex,
  });

  final AuthController controller;
  final List<Video> videos;
  final int initialIndex;

  @override
  State<VideoPlayerScreen> createState() => _VideoPlayerScreenState();
}

class _VideoPlayerScreenState extends State<VideoPlayerScreen> {
  late final PageController _pages = PageController(initialPage: widget.initialIndex);
  late final List<Video> _videos = List.of(widget.videos);
  late int _current = widget.initialIndex;

  @override
  void dispose() {
    _pages.dispose();
    super.dispose();
  }

  Future<void> _delete(Video video) async {
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Delete this video?'),
        content: const Text('It will be removed for everyone. This cannot be undone.'),
        actions: [
          TextButton(
              onPressed: () => Navigator.of(dialogContext).pop(false), child: const Text('Cancel')),
          FilledButton(
              onPressed: () => Navigator.of(dialogContext).pop(true), child: const Text('Delete')),
        ],
      ),
    );
    final token = widget.controller.token;
    if (confirmed != true || token == null || !mounted) return;
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);
    try {
      await widget.controller.api.deleteVideo(token, video.id);
      widget.controller.videoPosted();
      messenger.showSnackBar(const SnackBar(content: Text('Video deleted')));
      if (_videos.length <= 1) {
        navigator.pop();
        return;
      }
      setState(() {
        _videos.remove(video);
        if (_current >= _videos.length) _current = _videos.length - 1;
      });
    } on ApiException catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(e.message)));
    }
  }

  @override
  Widget build(BuildContext context) {
    final myId = widget.controller.user?.id;
    return Scaffold(
      backgroundColor: Colors.black,
      extendBodyBehindAppBar: true,
      appBar: AppBar(
        backgroundColor: Colors.transparent,
        foregroundColor: Colors.white,
        elevation: 0,
      ),
      body: PageView.builder(
        controller: _pages,
        scrollDirection: Axis.vertical,
        itemCount: _videos.length,
        onPageChanged: (index) => setState(() => _current = index),
        itemBuilder: (context, index) {
          final video = _videos[index];
          return VideoPage(
            key: ValueKey(video.id),
            video: video,
            active: index == _current,
            controller: widget.controller,
            trailing: video.author.id == myId
                ? PopupMenuButton<String>(
                    icon: const Icon(Icons.more_vert, color: Colors.white),
                    onSelected: (_) => _delete(video),
                    itemBuilder: (_) => const [
                      PopupMenuItem(value: 'delete', child: Text('Delete video')),
                    ],
                  )
                : null,
          );
        },
      ),
    );
  }
}
