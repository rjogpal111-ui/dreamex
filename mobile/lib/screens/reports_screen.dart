import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/report.dart';
import '../widgets/profile_header.dart';
import '../widgets/video_page.dart';
import 'user_profile_screen.dart';

/// Moderators only: reports waiting for review, and the ones already dealt with.
class ReportsScreen extends StatelessWidget {
  const ReportsScreen({super.key, required this.controller});

  final AuthController controller;

  @override
  Widget build(BuildContext context) {
    return DefaultTabController(
      length: 2,
      child: Scaffold(
        appBar: AppBar(
          title: const Text('Review reports'),
          bottom: const TabBar(tabs: [Tab(text: 'Open'), Tab(text: 'Closed')]),
        ),
        body: TabBarView(children: [
          _ReportList(controller: controller, open: true),
          _ReportList(controller: controller, open: false),
        ]),
      ),
    );
  }
}

class _ReportList extends StatefulWidget {
  const _ReportList({required this.controller, required this.open});

  final AuthController controller;
  final bool open;

  @override
  State<_ReportList> createState() => _ReportListState();
}

class _ReportListState extends State<_ReportList> with AutomaticKeepAliveClientMixin {
  List<Report>? _reports;
  String? _error;
  int _page = 0;
  bool _hasMore = true;
  bool _loadingMore = false;
  final Set<int> _busy = {};

  @override
  bool get wantKeepAlive => true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final token = widget.controller.token;
    if (token == null) return;
    try {
      final reports = await widget.controller.api.reports(token, open: widget.open);
      if (!mounted) return;
      setState(() {
        _reports = reports;
        _page = 0;
        _hasMore = reports.isNotEmpty;
        _error = null;
      });
    } on ApiException catch (e) {
      if (mounted) setState(() => _error = e.message);
    }
  }

  Future<void> _loadMore() async {
    final token = widget.controller.token;
    if (token == null || _loadingMore || !_hasMore) return;
    _loadingMore = true;
    try {
      final more = await widget.controller.api.reports(token, open: widget.open, page: _page + 1);
      if (!mounted) return;
      setState(() {
        _page++;
        _hasMore = more.isNotEmpty;
        _reports = [...?_reports, ...more];
      });
    } on ApiException {
      // Scrolling again will retry.
    } finally {
      _loadingMore = false;
    }
  }

  Future<bool> _confirm(String title, String body, String button) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text(title),
        content: Text(body),
        actions: [
          TextButton(onPressed: () => Navigator.of(dialogContext).pop(false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.of(dialogContext).pop(true), child: Text(button)),
        ],
      ),
    );
    return ok == true;
  }

  /// [action] is 'dismiss', 'remove-video' or 'ban-user'.
  Future<void> _resolve(Report report, String action) async {
    final user = report.reportedUser;
    final ok = switch (action) {
      'remove-video' => await _confirm('Remove this video?',
          'It will be deleted for everyone. Other reports about it will be closed too.', 'Remove'),
      'ban-user' => await _confirm('Ban @${user?.username}?',
          'They will be logged out and cannot log in. Their profile and videos will be hidden. '
              'You can unban them later from the Closed tab.',
          'Ban'),
      _ => true,
    };
    final token = widget.controller.token;
    if (!ok || token == null || !mounted) return;
    final messenger = ScaffoldMessenger.of(context);
    setState(() => _busy.add(report.id));
    try {
      final closed = await widget.controller.api.resolveReport(token, report.id, action);
      messenger.showSnackBar(SnackBar(content: Text(closed.actionText)));
      if (action != 'dismiss') widget.controller.videoPosted(); // video lists should reload
      await _load();
    } on ApiException catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _busy.remove(report.id));
    }
  }

  Future<void> _unban(Report report) async {
    final user = report.reportedUser;
    final token = widget.controller.token;
    if (user == null || token == null) return;
    if (!await _confirm('Unban @${user.username}?', 'They can log in again and their videos come back.',
        'Unban')) {
      return;
    }
    if (!mounted) return;
    final messenger = ScaffoldMessenger.of(context);
    try {
      await widget.controller.api.unban(token, user.username);
      messenger.showSnackBar(SnackBar(content: Text('@${user.username} can log in again')));
      widget.controller.videoPosted();
      await _load();
    } on ApiException catch (e) {
      messenger.showSnackBar(SnackBar(content: Text(e.message)));
    }
  }

  void _watch(Report report) {
    final video = report.video;
    final user = report.reportedUser;
    if (video == null || user == null) return;
    Navigator.of(context).push(MaterialPageRoute<void>(
      builder: (_) => Scaffold(
        backgroundColor: Colors.black,
        appBar: AppBar(backgroundColor: Colors.black, title: const Text('Reported video')),
        body: VideoPage(video: video.toVideo(user.toUser()), active: true),
      ),
    ));
  }

  void _openProfile(Report report) {
    final user = report.reportedUser;
    if (user == null || user.banned) return;
    Navigator.of(context).push(MaterialPageRoute<void>(
      builder: (_) => UserProfileScreen(controller: widget.controller, username: user.username),
    ));
  }

  @override
  Widget build(BuildContext context) {
    super.build(context);
    final reports = _reports;
    if (_error != null && reports == null) {
      return Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Text(_error!),
          TextButton(onPressed: _load, child: const Text('Try again')),
        ]),
      );
    }
    if (reports == null) return const Center(child: CircularProgressIndicator());
    return RefreshIndicator(
      onRefresh: _load,
      child: reports.isEmpty
          ? ListView(children: [
              const SizedBox(height: 120),
              Center(child: Text(widget.open ? 'No reports waiting. All clear!' : 'Nothing dealt with yet.')),
            ])
          : ListView.builder(
              padding: const EdgeInsets.all(12),
              itemCount: reports.length,
              itemBuilder: (context, index) {
                if (index >= reports.length - 5) _loadMore();
                return _card(context, reports[index]);
              },
            ),
    );
  }

  Widget _card(BuildContext context, Report report) {
    final theme = Theme.of(context);
    final video = report.video;
    final user = report.reportedUser;
    final busy = _busy.contains(report.id);
    final date = report.createdAt.toLocal().toString().substring(0, 16);
    final about = video != null
        ? 'Video by @${user?.username ?? 'unknown'}'
        : report.action == 'VIDEO_REMOVED'
            ? 'Video (removed)'
            : user != null
                ? 'Account @${user.username}'
                : 'Deleted video or account';

    return Card(
      margin: const EdgeInsets.only(bottom: 12),
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            if (video != null)
              GestureDetector(
                onTap: () => _watch(report),
                child: ClipRRect(
                  borderRadius: BorderRadius.circular(6),
                  child: Stack(alignment: Alignment.center, children: [
                    Image.network(video.thumbnailUrl, width: 64, height: 100, fit: BoxFit.cover,
                        errorBuilder: (context, error, stack) =>
                            Container(width: 64, height: 100, color: Colors.black26)),
                    const Icon(Icons.play_arrow, color: Colors.white),
                  ]),
                ),
              )
            else if (user != null)
              GestureDetector(onTap: () => _openProfile(report), child: UserAvatar(user: user.toUser())),
            const SizedBox(width: 12),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(about, style: theme.textTheme.titleSmall),
                if (video?.caption != null)
                  Text(video!.caption!, maxLines: 2, overflow: TextOverflow.ellipsis,
                      style: theme.textTheme.bodySmall),
                const SizedBox(height: 6),
                Text('"${report.reason}"', style: theme.textTheme.bodyMedium),
                const SizedBox(height: 6),
                Text(
                  'Reported by @${report.reporterUsername ?? 'deleted account'} · $date'
                  '${report.reportsOnTarget > 1 ? ' · ${report.reportsOnTarget} reports in total' : ''}',
                  style: theme.textTheme.bodySmall,
                ),
                if (!report.isOpen)
                  Text(
                    '${report.actionText}${report.resolvedByUsername != null ? ' by @${report.resolvedByUsername}' : ''}',
                    style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.primary),
                  ),
                if (user != null && user.banned)
                  Text('@${user.username} is banned',
                      style: theme.textTheme.bodySmall?.copyWith(color: theme.colorScheme.error)),
              ]),
            ),
          ]),
          const SizedBox(height: 8),
          if (busy)
            const LinearProgressIndicator()
          else if (report.isOpen)
            Wrap(spacing: 8, runSpacing: 4, alignment: WrapAlignment.end, children: [
              TextButton(onPressed: () => _resolve(report, 'dismiss'), child: const Text('Dismiss')),
              if (video != null)
                TextButton(
                    onPressed: () => _resolve(report, 'remove-video'), child: const Text('Remove video')),
              if (user != null && !user.banned)
                TextButton(
                  style: TextButton.styleFrom(foregroundColor: theme.colorScheme.error),
                  onPressed: () => _resolve(report, 'ban-user'),
                  child: const Text('Ban user'),
                ),
            ])
          else if (user != null && user.banned)
            Align(
              alignment: Alignment.centerRight,
              child: TextButton(onPressed: () => _unban(report), child: const Text('Unban')),
            ),
        ]),
      ),
    );
  }
}
