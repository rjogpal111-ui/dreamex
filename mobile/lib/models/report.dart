import 'user.dart';
import 'video.dart';

/// A report as a moderator sees it.
class Report {
  const Report({
    required this.id,
    required this.reason,
    required this.status,
    required this.createdAt,
    this.action,
    this.reporterUsername,
    this.resolvedByUsername,
    this.video,
    this.reportedUser,
    this.reportsOnTarget = 1,
  });

  final int id;
  final String reason;

  /// OPEN, RESOLVED or DISMISSED.
  final String status;

  /// DISMISSED, VIDEO_REMOVED or USER_BANNED once dealt with.
  final String? action;
  final DateTime createdAt;
  final String? reporterUsername;
  final String? resolvedByUsername;

  /// Null for a report about a person, or once the video was removed.
  final ReportedVideo? video;

  /// The person reported, or the video's author.
  final ReportedUser? reportedUser;

  /// How many reports this video or person has had in total.
  final int reportsOnTarget;

  bool get isOpen => status == 'OPEN';

  String get actionText => switch (action) {
        'DISMISSED' => 'Dismissed',
        'VIDEO_REMOVED' => 'Video removed',
        'USER_BANNED' => 'User banned',
        _ => 'Open',
      };

  factory Report.fromJson(Map<String, dynamic> json) {
    final video = json['video'];
    final user = json['reportedUser'];
    return Report(
      id: (json['id'] as num).toInt(),
      reason: json['reason'] as String? ?? '',
      status: json['status'] as String? ?? 'OPEN',
      action: json['action'] as String?,
      createdAt: DateTime.tryParse('${json['createdAt']}Z') ?? DateTime.now(),
      reporterUsername: json['reporterUsername'] as String?,
      resolvedByUsername: json['resolvedByUsername'] as String?,
      video: video is Map<String, dynamic> ? ReportedVideo.fromJson(video) : null,
      reportedUser: user is Map<String, dynamic> ? ReportedUser.fromJson(user) : null,
      reportsOnTarget: (json['reportsOnTarget'] as num?)?.toInt() ?? 1,
    );
  }
}

class ReportedVideo {
  const ReportedVideo({required this.id, required this.videoUrl, required this.thumbnailUrl, this.caption});

  final int id;
  final String videoUrl;
  final String thumbnailUrl;
  final String? caption;

  factory ReportedVideo.fromJson(Map<String, dynamic> json) => ReportedVideo(
        id: (json['id'] as num).toInt(),
        videoUrl: json['videoUrl'] as String,
        thumbnailUrl: json['thumbnailUrl'] as String,
        caption: json['caption'] as String?,
      );

  /// As a normal video, so the usual player can show it.
  Video toVideo(User author) =>
      Video(id: id, videoUrl: videoUrl, thumbnailUrl: thumbnailUrl, author: author, caption: caption);
}

class ReportedUser {
  const ReportedUser({
    required this.id,
    required this.username,
    this.displayName,
    this.avatarUrl,
    this.banned = false,
  });

  final int id;
  final String username;
  final String? displayName;
  final String? avatarUrl;
  final bool banned;

  User toUser() => User(id: id, username: username, displayName: displayName, avatarUrl: avatarUrl);

  factory ReportedUser.fromJson(Map<String, dynamic> json) => ReportedUser(
        id: (json['id'] as num).toInt(),
        username: json['username'] as String,
        displayName: json['displayName'] as String?,
        avatarUrl: json['avatarUrl'] as String?,
        banned: json['banned'] as bool? ?? false,
      );
}
