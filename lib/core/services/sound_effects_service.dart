import 'dart:async';
import 'dart:io' show Platform;

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:just_audio/just_audio.dart';
import 'package:shared_preferences/shared_preferences.dart';

bool get soundEffectsSupported => !kIsWeb && Platform.isAndroid;

final androidEqualizerProvider = Provider<AndroidEqualizer?>(
  (_) => soundEffectsSupported ? AndroidEqualizer() : null,
);

final androidLoudnessEnhancerProvider = Provider<AndroidLoudnessEnhancer?>(
  (_) => soundEffectsSupported ? AndroidLoudnessEnhancer() : null,
);

/// Band gains in dB at a given centre frequency (Hz).
class EqPreset {
  const EqPreset(this.name, this.gainAt);
  final String name;
  final double Function(double hz) gainAt;
}

double _lerp(double hz, List<(double, double)> points) {
  if (hz <= points.first.$1) return points.first.$2;
  for (var i = 1; i < points.length; i++) {
    final (x1, y1) = points[i];
    if (hz <= x1) {
      final (x0, y0) = points[i - 1];
      return y0 + (y1 - y0) * (hz - x0) / (x1 - x0);
    }
  }
  return points.last.$2;
}

final List<EqPreset> eqPresets = [
  EqPreset('Flat', (_) => 0),
  EqPreset('Bass Boost', (hz) => _lerp(hz, [(60, 6), (250, 4), (1000, 0)])),
  EqPreset(
    'Treble Boost',
    (hz) => _lerp(hz, [(1000, 0), (4000, 3), (14000, 6)]),
  ),
  EqPreset(
    'Vocal',
    (hz) => _lerp(hz, [(60, -2), (500, 1), (2000, 4), (6000, 2), (14000, -1)]),
  ),
  EqPreset(
    'Rock',
    (hz) => _lerp(hz, [(60, 4), (250, 2), (1000, -1), (4000, 3), (14000, 4)]),
  ),
  EqPreset(
    'Loudness',
    (hz) => _lerp(hz, [(60, 5), (500, 0), (3000, 0), (14000, 5)]),
  ),
];

const List<int> loudnessLevels = [0, 3, 6, 9, 12];

class SoundEffectsState {
  const SoundEffectsState({
    this.equalizerOn = false,
    this.preset = 0,
    this.loudnessDb = 0,
  });
  final bool equalizerOn;
  final int preset;
  final int loudnessDb;

  SoundEffectsState copyWith({bool? equalizerOn, int? preset, int? loudnessDb}) =>
      SoundEffectsState(
        equalizerOn: equalizerOn ?? this.equalizerOn,
        preset: preset ?? this.preset,
        loudnessDb: loudnessDb ?? this.loudnessDb,
      );
}

final soundEffectsProvider =
    NotifierProvider<SoundEffectsController, SoundEffectsState>(
      SoundEffectsController.new,
    );

class SoundEffectsController extends Notifier<SoundEffectsState> {
  static const _kOn = 'sound_eq_on';
  static const _kPreset = 'sound_eq_preset';
  static const _kLoudness = 'sound_loudness_db';

  @override
  SoundEffectsState build() {
    if (soundEffectsSupported) unawaited(_load());
    return const SoundEffectsState();
  }

  Future<void> _load() async {
    final prefs = SharedPreferencesAsync();
    final loaded = SoundEffectsState(
      equalizerOn: await prefs.getBool(_kOn) ?? false,
      preset: ((await prefs.getInt(_kPreset)) ?? 0).clamp(
        0,
        eqPresets.length - 1,
      ),
      loudnessDb: await prefs.getInt(_kLoudness) ?? 0,
    );
    if (!ref.mounted) return;
    state = loaded;
    await _apply();
  }

  Future<void> _save() async {
    final prefs = SharedPreferencesAsync();
    await prefs.setBool(_kOn, state.equalizerOn);
    await prefs.setInt(_kPreset, state.preset);
    await prefs.setInt(_kLoudness, state.loudnessDb);
  }

  /// The effects can only be configured once the player has an Android audio
  /// session, so this may wait until the first song is loaded.
  Future<void> _apply() async {
    final eq = ref.read(androidEqualizerProvider);
    final loud = ref.read(androidLoudnessEnhancerProvider);
    final s = state;
    try {
      if (eq != null) {
        await eq.setEnabled(s.equalizerOn);
        final params = await eq.parameters;
        final preset = eqPresets[s.preset];
        for (final band in params.bands) {
          final gain = preset
              .gainAt(band.centerFrequency)
              .clamp(params.minDecibels, params.maxDecibels);
          await band.setGain(gain.toDouble());
        }
      }
      if (loud != null) {
        await loud.setEnabled(s.loudnessDb > 0);
        await loud.setTargetGain(s.loudnessDb.toDouble());
      }
    } catch (error) {
      debugPrint('Sound effects unavailable: $error');
    }
  }

  Future<void> toggleEqualizer() async {
    state = state.copyWith(equalizerOn: !state.equalizerOn);
    await _save();
    unawaited(_apply());
  }

  Future<void> selectPreset(int index) async {
    state = state.copyWith(preset: index, equalizerOn: true);
    await _save();
    unawaited(_apply());
  }

  Future<void> cycleLoudness() async {
    final next =
        loudnessLevels[(loudnessLevels.indexOf(state.loudnessDb) + 1) %
            loudnessLevels.length];
    state = state.copyWith(loudnessDb: next);
    await _save();
    unawaited(_apply());
  }
}
