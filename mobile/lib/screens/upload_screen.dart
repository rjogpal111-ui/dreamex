import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../media/cloudinary_uploader.dart';

class UploadScreen extends StatefulWidget {
  const UploadScreen({super.key, required this.controller});

  final AuthController controller;

  @override
  State<UploadScreen> createState() => _UploadScreenState();
}

class _UploadScreenState extends State<UploadScreen> {
  final _caption = TextEditingController();
  XFile? _file;
  int? _sizeBytes;
  double? _progress;
  bool _busy = false;
  String? _error;
  CancelToken? _cancel;

  @override
  void dispose() {
    _cancel?.cancel();
    _caption.dispose();
    super.dispose();
  }

  Future<void> _pick() async {
    final picked = await ImagePicker().pickVideo(source: ImageSource.gallery);
    if (picked == null) return;
    final size = await picked.length();
    if (!mounted) return;
    setState(() {
      _file = picked;
      _sizeBytes = size;
      _error = null;
    });
  }

  Future<void> _upload() async {
    final file = _file;
    final token = widget.controller.token;
    if (file == null || token == null) return;
    setState(() {
      _busy = true;
      _error = null;
      _progress = 0;
    });
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);
    try {
      final api = widget.controller.api;
      final ticket = await api.uploadTicket(token, 'video');
      if ((_sizeBytes ?? 0) > ticket.maxBytes) {
        throw ApiException('This video is too big. The limit is ${ticket.maxBytes ~/ (1024 * 1024)} MB.');
      }
      _cancel = CancelToken();
      final uploaded = await CloudinaryUploader().upload(
        file.path,
        ticket,
        cancelToken: _cancel,
        onProgress: (p) {
          if (mounted) setState(() => _progress = p);
        },
      );
      await api.createVideo(
        token,
        publicId: uploaded.publicId,
        caption: _caption.text,
        durationSeconds: uploaded.durationSeconds,
        width: uploaded.width,
        height: uploaded.height,
      );
      widget.controller.videoPosted();
      messenger.showSnackBar(const SnackBar(content: Text('Video posted')));
      navigator.pop();
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _error = e.message);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  String _sizeLabel(int bytes) => '${(bytes / (1024 * 1024)).toStringAsFixed(1)} MB';

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final file = _file;
    return Scaffold(
      appBar: AppBar(title: const Text('New video')),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.all(24),
          children: [
            OutlinedButton.icon(
              onPressed: _busy ? null : _pick,
              icon: const Icon(Icons.video_library),
              label: Text(file == null ? 'Choose video' : 'Choose another video'),
            ),
            if (file != null) ...[
              const SizedBox(height: 12),
              ListTile(
                leading: const Icon(Icons.movie),
                title: Text(file.name, maxLines: 1, overflow: TextOverflow.ellipsis),
                subtitle: _sizeBytes == null ? null : Text(_sizeLabel(_sizeBytes!)),
              ),
            ],
            const SizedBox(height: 16),
            TextField(
              controller: _caption,
              maxLength: 2200,
              maxLines: 4,
              minLines: 2,
              enabled: !_busy,
              decoration: const InputDecoration(
                labelText: 'Caption',
                hintText: 'Say something about your video',
                border: OutlineInputBorder(),
              ),
            ),
            if (_busy && _progress != null) ...[
              const SizedBox(height: 16),
              LinearProgressIndicator(value: _progress),
              const SizedBox(height: 8),
              Text(_progress! < 1
                  ? 'Uploading ${(_progress! * 100).round()}%'
                  : 'Finishing...'),
            ],
            if (_error != null) ...[
              const SizedBox(height: 12),
              Text(_error!, style: TextStyle(color: theme.colorScheme.error)),
            ],
            const SizedBox(height: 24),
            FilledButton.icon(
              onPressed: file == null || _busy ? null : _upload,
              icon: const Icon(Icons.cloud_upload),
              label: const Text('Post video'),
            ),
            const SizedBox(height: 12),
            Text('Up to 100 MB. Keep the app open while it uploads.',
                textAlign: TextAlign.center, style: theme.textTheme.bodySmall),
          ],
        ),
      ),
    );
  }
}
