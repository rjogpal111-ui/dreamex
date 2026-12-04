import 'user.dart';

class Video {
  const Video({
    required this.id,
    required this.videoUrl,
    required this.thumbnailUrl,
    required this.author,
    this.caption,
    this.durationSeconds,
    this.width,
    this.height,
  });

  final int id;
  final String videoUrl;
  final String thumbnailUrl;
  final User author;
  final String? caption;
  final double? durationSeconds;
  final int? width;
  final int? height;

  factory Video.fromJson(Map<String, dynamic> json) => Video(
        id: (json['id'] as num).toInt(),
        videoUrl: json['videoUrl'] as String,
        thumbnailUrl: json['thumbnailUrl'] as String,
        author: User.fromJson(json['author'] as Map<String, dynamic>),
        caption: json['caption'] as String?,
        durationSeconds: (json['durationSeconds'] as num?)?.toDouble(),
        width: (json['width'] as num?)?.toInt(),
        height: (json['height'] as num?)?.toInt(),
      );
}
