/// A one-time permission slip from our server to upload one file to Cloudinary.
class UploadTicket {
  const UploadTicket({
    required this.uploadUrl,
    required this.apiKey,
    required this.timestamp,
    required this.publicId,
    required this.signature,
    required this.maxBytes,
  });

  final String uploadUrl;
  final String apiKey;
  final int timestamp;
  final String publicId;
  final String signature;
  final int maxBytes;

  factory UploadTicket.fromJson(Map<String, dynamic> json) => UploadTicket(
        uploadUrl: json['uploadUrl'] as String,
        apiKey: json['apiKey'] as String,
        timestamp: (json['timestamp'] as num).toInt(),
        publicId: json['publicId'] as String,
        signature: json['signature'] as String,
        maxBytes: (json['maxBytes'] as num).toInt(),
      );
}
