import 'package:flutter/material.dart';
import 'package:video_player/video_player.dart';

import '../models/video.dart';
import 'profile_header.dart';

/// One full-screen video: plays while [active], loops, tap to pause.
class VideoPage extends StatefulWidget {
  const VideoPage({
    super.key,
    required this.video,
    required this.active,
    this.onAuthorTap,
    this.trailing,
  });

  final Video video;
  final bool active;
  final VoidCallback? onAuthorTap;

  /// Extra buttons shown on the right, e.g. a delete menu.
  final Widget? trailing;

  @override
  State<VideoPage> createState() => _VideoPageState();
}

class _VideoPageState extends State<VideoPage> {
  late final VideoPlayerController _player;
  bool _ready = false;
  bool _failed = false;
  bool _pausedByUser = false;

  @override
  void initState() {
    super.initState();
    _player = VideoPlayerController.networkUrl(Uri.parse(widget.video.videoUrl));
    _start();
  }

  Future<void> _start() async {
    try {
      await _player.initialize();
      await _player.setLooping(true);
      if (!mounted) return;
      setState(() => _ready = true);
      _sync();
    } catch (_) {
      if (mounted) setState(() => _failed = true);
    }
  }

  @override
  void didUpdateWidget(VideoPage oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.active != widget.active) {
      if (!widget.active) _pausedByUser = false;
      _sync();
    }
  }

  void _sync() {
    if (!_ready) return;
    if (widget.active && !_pausedByUser) {
      _player.play();
    } else {
      _player.pause();
    }
  }

  void _togglePause() {
    if (!_ready) return;
    setState(() => _pausedByUser = !_pausedByUser);
    _sync();
  }

  @override
  void dispose() {
    _player.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final video = widget.video;
    final caption = video.caption;
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: _togglePause,
      child: Stack(
        fit: StackFit.expand,
        children: [
          const ColoredBox(color: Colors.black),
          if (_ready)
            Center(
              child: AspectRatio(
                aspectRatio: _player.value.aspectRatio,
                child: VideoPlayer(_player),
              ),
            )
          else
            Image.network(
              video.thumbnailUrl,
              fit: BoxFit.contain,
              errorBuilder: (context, error, stack) => const SizedBox.shrink(),
            ),
          if (!_ready && !_failed) const Center(child: CircularProgressIndicator()),
          if (_failed)
            const Center(
              child: Text('Could not play this video', style: TextStyle(color: Colors.white)),
            ),
          if (_ready && _pausedByUser)
            const Center(child: Icon(Icons.play_arrow, size: 80, color: Colors.white70)),
          // Bottom info with a dark fade so the text is readable on any video.
          Positioned(
            left: 0,
            right: 0,
            bottom: 0,
            child: DecoratedBox(
              decoration: const BoxDecoration(
                gradient: LinearGradient(
                  begin: Alignment.bottomCenter,
                  end: Alignment.topCenter,
                  colors: [Colors.black87, Colors.transparent],
                ),
              ),
              child: Padding(
                padding: const EdgeInsets.fromLTRB(16, 48, 80, 24),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    InkWell(
                      onTap: widget.onAuthorTap,
                      child: Row(mainAxisSize: MainAxisSize.min, children: [
                        UserAvatar(user: video.author, radius: 18),
                        const SizedBox(width: 8),
                        Text('@${video.author.username}',
                            style: const TextStyle(
                                color: Colors.white, fontWeight: FontWeight.bold, fontSize: 16)),
                      ]),
                    ),
                    if (caption != null && caption.isNotEmpty) ...[
                      const SizedBox(height: 8),
                      Text(caption,
                          maxLines: 3,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(color: Colors.white)),
                    ],
                  ],
                ),
              ),
            ),
          ),
          if (widget.trailing != null)
            Positioned(right: 8, bottom: 32, child: widget.trailing!),
          if (_ready)
            Positioned(
              left: 0,
              right: 0,
              bottom: 0,
              child: VideoProgressIndicator(
                _player,
                allowScrubbing: true,
                padding: EdgeInsets.zero,
                colors: const VideoProgressColors(playedColor: Colors.white),
              ),
            ),
        ],
      ),
    );
  }
}
