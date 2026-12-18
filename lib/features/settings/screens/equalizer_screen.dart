import 'package:classipod/core/navigation/routes.dart';
import 'package:classipod/core/services/sound_effects_service.dart';
import 'package:classipod/features/custom_screen_elements/custom_screen.dart';
import 'package:classipod/features/settings/widgets/settings_list_tile.dart';
import 'package:cupertino_ui/cupertino_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

class EqualizerScreen extends ConsumerStatefulWidget {
  const EqualizerScreen({super.key});

  @override
  ConsumerState createState() => _EqualizerScreenState();
}

class _EqualizerScreenState extends ConsumerState<EqualizerScreen>
    with CustomScreen {
  @override
  String get routeName => Routes.equalizer.name;

  // 0: on/off, 1..n: presets, last: loudness
  @override
  List<int> get displayItems =>
      List.generate(eqPresets.length + 2, (index) => index);

  @override
  Future<void> onSelectPressed() => _activate(selectedDisplayItem);

  Future<void> _activate(int index) async {
    setState(() => selectedDisplayItem = index);
    final controller = ref.read(soundEffectsProvider.notifier);
    if (index == 0) {
      await controller.toggleEqualizer();
    } else if (index <= eqPresets.length) {
      await controller.selectPreset(index - 1);
    } else {
      await controller.cycleLoudness();
    }
  }

  @override
  Widget build(BuildContext context) {
    final state = ref.watch(soundEffectsProvider);
    String title(int index) {
      if (index == 0) return 'Equalizer';
      if (index <= eqPresets.length) return eqPresets[index - 1].name;
      return 'Loudness boost';
    }

    String? value(int index) {
      if (index == 0) return state.equalizerOn ? 'On' : 'Off';
      if (index <= eqPresets.length) {
        return state.preset == index - 1 && state.equalizerOn ? '✓' : null;
      }
      return state.loudnessDb == 0 ? 'Off' : '+${state.loudnessDb} dB';
    }

    return CupertinoPageScaffold(
      child: soundEffectsSupported
          ? CupertinoScrollbar(
              controller: scrollController,
              child: ListView.builder(
                controller: scrollController,
                itemCount: displayItems.length,
                itemBuilder: (context, index) => SettingsListTile(
                  text: title(index),
                  value: value(index),
                  isSelected: selectedDisplayItem == index,
                  onTap: () async => _activate(index),
                ),
              ),
            )
          : const Center(child: Text('Android only')),
    );
  }
}
