import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/video.dart';
import '../screens/video_player_screen.dart';
import '../util/format.dart';

/// Three-across grid of one person's video thumbnails.
class VideoGrid extends StatefulWidget {
  const VideoGrid({
    super.key,
    required this.controller,
    required this.username,
    this.version = 0,
  });

  final AuthController controller;
  final String username;

  /// Change this number to make the grid reload.
  final int version;

  @override
  State<VideoGrid> createState() => _VideoGridState();
}

class _VideoGridState extends State<VideoGrid> {
  List<Video>? _videos;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load(initial: true);
  }

  @override
  void didUpdateWidget(VideoGrid oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.version != widget.version || oldWidget.username != widget.username) {
      _load();
    }
  }

  /// [initial] is true when called from initState, where setState is not allowed.
  Future<void> _load({bool initial = false}) async {
    final token = widget.controller.token;
    if (token == null) {
      if (initial) {
        _videos = const [];
      } else {
        setState(() => _videos = const []);
      }
      return;
    }
    if (initial) {
      _error = null;
    } else {
      setState(() => _error = null);
    }
    try {
      final videos = await widget.controller.api.userVideos(token, widget.username);
      if (mounted) setState(() => _videos = videos);
    } on ApiException catch (e) {
      if (mounted) setState(() => _error = e.message);
    }
  }

  @override
  Widget build(BuildContext context) {
    final videos = _videos;
    if (_error != null) {
      return Column(children: [
        Text(_error!),
        TextButton(onPressed: () => _load(), child: const Text('Try again')),
      ]);
    }
    if (videos == null) {
      return const Padding(
        padding: EdgeInsets.all(24),
        child: Center(child: CircularProgressIndicator()),
      );
    }
    if (videos.isEmpty) {
      return const Card(
        child: ListTile(
          leading: Icon(Icons.video_library_outlined),
          title: Text('No videos yet'),
        ),
      );
    }
    return GridView.builder(
      shrinkWrap: true,
      physics: const NeverScrollableScrollPhysics(),
      itemCount: videos.length,
      gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
        crossAxisCount: 3,
        childAspectRatio: 9 / 16,
        crossAxisSpacing: 2,
        mainAxisSpacing: 2,
      ),
      itemBuilder: (context, index) {
        final video = videos[index];
        return GestureDetector(
          onTap: () => Navigator.of(context).push(MaterialPageRoute<void>(
            builder: (_) => VideoPlayerScreen(
              controller: widget.controller,
              videos: videos,
              initialIndex: index,
            ),
          )),
          child: Stack(fit: StackFit.expand, children: [
            Image.network(
              video.thumbnailUrl,
              fit: BoxFit.cover,
              errorBuilder: (context, error, stack) => const ColoredBox(
                color: Colors.black26,
                child: Center(child: Icon(Icons.movie_outlined)),
              ),
            ),
            Positioned(
              left: 4,
              bottom: 4,
              child: Row(mainAxisSize: MainAxisSize.min, children: [
                const Icon(Icons.play_arrow_outlined,
                    size: 16, color: Colors.white, shadows: [Shadow(blurRadius: 4)]),
                Text(compactCount(video.viewCount),
                    style: const TextStyle(
                        color: Colors.white, fontSize: 12, shadows: [Shadow(blurRadius: 4)])),
              ]),
            ),
          ]),
        );
      },
    );
  }
}
