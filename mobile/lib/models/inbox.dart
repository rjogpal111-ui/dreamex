import 'user.dart';

/// "Someone liked / commented on your video" or "started following you".
class AppNotification {
  const AppNotification({
    required this.id,
    required this.type,
    required this.actor,
    required this.read,
    this.videoId,
    this.thumbnailUrl,
    this.text,
  });

  final int id;

  /// LIKE, COMMENT or FOLLOW.
  final String type;
  final User actor;
  final bool read;
  final int? videoId;
  final String? thumbnailUrl;
  final String? text;

  String get sentence => switch (type) {
        'LIKE' => 'liked your video',
        'COMMENT' => 'commented: ${text ?? ''}',
        'FOLLOW' => 'started following you',
        _ => 'did something',
      };

  factory AppNotification.fromJson(Map<String, dynamic> json) => AppNotification(
        id: (json['id'] as num).toInt(),
        type: json['type'] as String,
        actor: User.fromJson(json['actor'] as Map<String, dynamic>),
        read: json['read'] as bool? ?? false,
        videoId: (json['videoId'] as num?)?.toInt(),
        thumbnailUrl: json['thumbnailUrl'] as String?,
        text: json['text'] as String?,
      );
}

class Conversation {
  const Conversation({
    required this.withUser,
    required this.lastMessage,
    required this.lastFromMe,
    required this.unreadCount,
  });

  final User withUser;
  final String lastMessage;
  final bool lastFromMe;
  final int unreadCount;

  factory Conversation.fromJson(Map<String, dynamic> json) => Conversation(
        withUser: User.fromJson(json['with'] as Map<String, dynamic>),
        lastMessage: json['lastMessage'] as String? ?? '',
        lastFromMe: json['lastFromMe'] as bool? ?? false,
        unreadCount: (json['unreadCount'] as num?)?.toInt() ?? 0,
      );
}

class ChatMessage {
  const ChatMessage({required this.id, required this.body, required this.fromMe});

  final int id;
  final String body;
  final bool fromMe;

  factory ChatMessage.fromJson(Map<String, dynamic> json) => ChatMessage(
        id: (json['id'] as num).toInt(),
        body: json['body'] as String,
        fromMe: json['fromMe'] as bool? ?? false,
      );
}
