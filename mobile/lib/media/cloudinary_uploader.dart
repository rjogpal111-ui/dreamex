import 'package:dio/dio.dart';

import '../api/api_client.dart';
import '../models/upload_ticket.dart';

/// What Cloudinary tells us about a file it stored.
class UploadedFile {
  const UploadedFile({required this.publicId, this.durationSeconds, this.width, this.height});

  final String publicId;
  final double? durationSeconds;
  final int? width;
  final int? height;
}

/// Sends a file from the phone straight to Cloudinary, reporting progress from 0.0 to 1.0.
class CloudinaryUploader {
  CloudinaryUploader({Dio? dio}) : _dio = dio ?? Dio();

  final Dio _dio;

  Future<UploadedFile> upload(
    String filePath,
    UploadTicket ticket, {
    void Function(double progress)? onProgress,
    CancelToken? cancelToken,
  }) async {
    final form = FormData.fromMap({
      'file': await MultipartFile.fromFile(filePath),
      'api_key': ticket.apiKey,
      'timestamp': ticket.timestamp.toString(),
      'public_id': ticket.publicId,
      'signature': ticket.signature,
    });
    try {
      final response = await _dio.post<Map<String, dynamic>>(
        ticket.uploadUrl,
        data: form,
        cancelToken: cancelToken,
        onSendProgress: (sent, total) {
          if (total > 0) onProgress?.call(sent / total);
        },
      );
      final json = response.data ?? const <String, dynamic>{};
      return UploadedFile(
        publicId: (json['public_id'] as String?) ?? ticket.publicId,
        durationSeconds: (json['duration'] as num?)?.toDouble(),
        width: (json['width'] as num?)?.toInt(),
        height: (json['height'] as num?)?.toInt(),
      );
    } on DioException catch (e) {
      if (CancelToken.isCancel(e)) throw ApiException('Upload cancelled');
      final data = e.response?.data;
      final message = data is Map && data['error'] is Map ? data['error']['message'] : null;
      throw ApiException(message is String
          ? 'Upload failed: $message'
          : 'Upload failed. Check your internet and try again.');
    }
  }
}
