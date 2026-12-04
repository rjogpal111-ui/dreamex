import 'dart:async';

import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/user.dart';
import '../widgets/profile_header.dart';
import 'user_profile_screen.dart';

class SearchTab extends StatefulWidget {
  const SearchTab({super.key, required this.controller});

  final AuthController controller;

  @override
  State<SearchTab> createState() => _SearchTabState();
}

class _SearchTabState extends State<SearchTab> {
  final _query = TextEditingController();
  Timer? _debounce;
  List<User> _results = const [];
  bool _busy = false;
  String? _error;
  int _requestNumber = 0;

  @override
  void dispose() {
    _debounce?.cancel();
    _query.dispose();
    super.dispose();
  }

  void _onChanged(String _) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 400), _search);
  }

  Future<void> _search() async {
    final token = widget.controller.token;
    final text = _query.text.trim();
    if (token == null) return;
    if (text.isEmpty) {
      setState(() {
        _results = const [];
        _error = null;
      });
      return;
    }
    final request = ++_requestNumber;
    setState(() {
      _busy = true;
      _error = null;
    });
    try {
      final results = await widget.controller.api.searchUsers(token, text);
      if (!mounted || request != _requestNumber) return;
      setState(() => _results = results);
    } on ApiException catch (e) {
      if (!mounted || request != _requestNumber) return;
      setState(() => _error = e.message);
    } finally {
      if (mounted && request == _requestNumber) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final hasQuery = _query.text.trim().isNotEmpty;
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.all(16),
          child: TextField(
            controller: _query,
            autocorrect: false,
            textInputAction: TextInputAction.search,
            onChanged: _onChanged,
            onSubmitted: (_) => _search(),
            decoration: InputDecoration(
              hintText: 'Search people by name or @username',
              prefixIcon: const Icon(Icons.search),
              suffixIcon: _busy
                  ? const Padding(
                      padding: EdgeInsets.all(14),
                      child: SizedBox(
                          width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2)),
                    )
                  : null,
              border: const OutlineInputBorder(),
            ),
          ),
        ),
        if (_error != null)
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
          ),
        Expanded(
          child: _results.isEmpty
              ? Center(
                  child: Text(hasQuery && !_busy && _error == null
                      ? 'No one found'
                      : 'Find friends on Dreamex'))
              : ListView.builder(
                  itemCount: _results.length,
                  itemBuilder: (context, index) {
                    final user = _results[index];
                    return ListTile(
                      leading: UserAvatar(user: user),
                      title: Text(user.name),
                      subtitle: Text('@${user.username}'),
                      onTap: () => Navigator.of(context).push(MaterialPageRoute<void>(
                        builder: (_) => UserProfileScreen(
                            controller: widget.controller, username: user.username),
                      )),
                    );
                  },
                ),
        ),
      ],
    );
  }
}
