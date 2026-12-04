import 'user.dart';

/// A profile plus counts, as seen by the signed-in user.
class ProfileDetails {
  const ProfileDetails({
    required this.user,
    required this.followerCount,
    required this.followingCount,
    required this.videoCount,
    required this.followedByMe,
    required this.me,
    this.blockedByMe = false,
  });

  final User user;
  final int followerCount;
  final int followingCount;
  final int videoCount;
  final bool followedByMe;
  final bool me;
  final bool blockedByMe;

  factory ProfileDetails.fromJson(Map<String, dynamic> json) => ProfileDetails(
        user: User.fromJson(json),
        followerCount: (json['followerCount'] as num?)?.toInt() ?? 0,
        followingCount: (json['followingCount'] as num?)?.toInt() ?? 0,
        videoCount: (json['videoCount'] as num?)?.toInt() ?? 0,
        followedByMe: json['followedByMe'] as bool? ?? false,
        me: json['me'] as bool? ?? false,
        blockedByMe: json['blockedByMe'] as bool? ?? false,
      );
}
