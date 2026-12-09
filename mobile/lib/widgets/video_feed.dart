import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/video.dart';
import '../screens/user_profile_screen.dart';
import 'video_page.dart';

/// Swipe-up feed of everyone's newest videos.
class VideoFeed extends StatefulWidget {
  const VideoFeed({
    super.key,
    required this.controller,
    required this.active,
    this.following = false,
    this.version = 0,
  });

  /// True for videos from people you follow; false for everyone's.
  final bool following;

  final AuthController controller;

  /// False while another tab is showing, so nothing plays in the background.
  final bool active;

  /// Change this number to reload from the top.
  final int version;

  @override
  State<VideoFeed> createState() => _VideoFeedState();
}

class _VideoFeedState extends State<VideoFeed> with WidgetsBindingObserver {
  final List<Video> _videos = [];
  int _current = 0;
  int _nextPage = 0;
  bool _loading = false;
  bool _reachedEnd = false;
  bool _appVisible = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _loadMore();
  }

  @override
  void didUpdateWidget(VideoFeed oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.version != widget.version || oldWidget.following != widget.following) _refresh();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    setState(() => _appVisible = state == AppLifecycleState.resumed);
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  Future<void> _refresh() async {
    _videos.clear();
    _nextPage = 0;
    _current = 0;
    _reachedEnd = false;
    await _loadMore();
  }

  Future<void> _loadMore() async {
    final token = widget.controller.token;
    if (token == null || _loading || _reachedEnd) return;
    _loading = true;
    _error = null;
    try {
      final api = widget.controller.api;
      final page = widget.following
          ? await api.followingVideos(token, page: _nextPage)
          : await api.latestVideos(token, page: _nextPage);
      if (!mounted) return;
      setState(() {
        // The ranking can shift between pages; don't show the same video twice.
        final seen = _videos.map((v) => v.id).toSet();
        _videos.addAll(page.where((v) => seen.add(v.id)));
        _nextPage++;
        if (page.length < 20) _reachedEnd = true;
      });
    } on ApiException catch (e) {
      if (mounted) setState(() => _error = e.message);
    } finally {
      _loading = false;
      if (mounted) setState(() {});
    }
  }

  void _openProfile(Video video) {
    Navigator.of(context).push(MaterialPageRoute<void>(
      builder: (_) => UserProfileScreen(controller: widget.controller, username: video.author.username),
    ));
  }

  @override
  Widget build(BuildContext context) {
    if (_videos.isEmpty) {
      return RefreshIndicator(
        onRefresh: _refresh,
        child: ListView(
          padding: const EdgeInsets.all(32),
          children: [
            const SizedBox(height: 120),
            if (_loading)
              const Center(child: CircularProgressIndicator())
            else ...[
              const Icon(Icons.play_circle_outline, size: 64),
              const SizedBox(height: 16),
              Text(
                  _error ??
                      (widget.following
                          ? 'No videos from people you follow yet.\nFind people in Search and tap Follow.'
                          : 'No videos yet.\nTap + to post the first one.'),
                  textAlign: TextAlign.center, style: Theme.of(context).textTheme.titleMedium),
              if (_error != null)
                TextButton(onPressed: _refresh, child: const Text('Try again')),
            ],
          ],
        ),
      );
    }
    return RefreshIndicator(
      onRefresh: _refresh,
      child: PageView.builder(
        scrollDirection: Axis.vertical,
        itemCount: _videos.length,
        onPageChanged: (index) {
          setState(() => _current = index);
          if (index >= _videos.length - 3) _loadMore();
        },
        itemBuilder: (context, index) {
          final video = _videos[index];
          return VideoPage(
            key: ValueKey(video.id),
            video: video,
            active: widget.active && _appVisible && index == _current,
            controller: widget.controller,
            onAuthorTap: () => _openProfile(video),
          );
        },
      ),
    );
  }
}
