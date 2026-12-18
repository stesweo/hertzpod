import 'dart:async';
import 'dart:math' as math;

import 'package:classipod/core/constants/assets.dart';
import 'package:classipod/core/constants/constants.dart';
import 'package:classipod/core/constants/keys.dart';
import 'package:classipod/core/custom_painter/next_button_custom_painter.dart';
import 'package:classipod/core/custom_painter/play_pause_button_custom_painter.dart';
import 'package:classipod/core/custom_painter/previous_button_custom_painter.dart';
import 'package:classipod/core/extensions/build_context_extensions.dart';
import 'package:classipod/core/navigation/routes.dart';
import 'package:classipod/features/device/logic/wheel_gesture.dart';
import 'package:classipod/features/device/models/device_action.dart';
import 'package:classipod/features/device/services/device_buttons_service_provider.dart';
import 'package:classipod/features/menu/controller/split_screen_controller.dart';
import 'package:classipod/features/settings/controller/settings_preferences_controller.dart';
import 'package:classipod/features/settings/models/click_wheel_sensitivity.dart';
import 'package:classipod/features/settings/models/click_wheel_size.dart';
import 'package:classipod/features/settings/models/device_color.dart';
import 'package:cupertino_ui/cupertino_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

class DeviceControls extends ConsumerStatefulWidget {
  const DeviceControls({super.key});

  @override
  ConsumerState createState() => _DeviceControlsState();
}

class _DeviceControlsState extends ConsumerState<DeviceControls> {
  WheelGesture? _gesture;
  int? _pointer;
  Offset _downPosition = Offset.zero;
  Offset _shift = Offset.zero;
  Timer? _longPressTimer;
  bool _longPressed = false;

  DeviceButtonsServiceNotifier get _buttons =>
      ref.read(deviceButtonsServiceProvider.notifier);

  void _onPointerDown(PointerDownEvent event, WheelGesture gesture) {
    if (_pointer != null) return;
    final radius = gesture.diameter / 2;
    // The touch box can be larger than the wheel drawn in it.
    final box = context.size ?? Size.square(gesture.diameter);
    _shift = Offset(radius, radius) - box.center(Offset.zero);
    final position = event.localPosition + _shift;
    if ((position - Offset(radius, radius)).distance > radius) return;
    _pointer = event.pointer;
    _gesture = gesture..down(position);
    _downPosition = position;
    _longPressed = false;
    ref.read(clickWheelGestureProvider.notifier).active = true;
    if (gesture.canLongPress(position)) {
      _longPressTimer = Timer(
        const Duration(milliseconds: 500),
        () => _onLongPress(gesture.zoneAt(position)),
      );
    }
  }

  void _onPointerMove(PointerMoveEvent event) {
    final gesture = _gesture;
    if (event.pointer != _pointer || gesture == null) return;
    final steps = gesture.move(event.localPosition + _shift);
    if (gesture.moved) _longPressTimer?.cancel();
    if (_longPressed || steps == 0) return;
    ref.read(splitScreenControllerProvider.notifier).onClickWheelScroll();
    final action = steps > 0
        ? DeviceAction.rotateForward
        : DeviceAction.rotateBackward;
    for (var i = 0; i < steps.abs(); i++) {
      unawaited(_buttons.setDeviceAction(action));
    }
  }

  void _onPointerUp(PointerEvent event) {
    final gesture = _gesture;
    if (event.pointer != _pointer || gesture == null) return;
    _longPressTimer?.cancel();
    _pointer = null;
    _gesture = null;
    ref.read(clickWheelGestureProvider.notifier).active = false;
    if (_longPressed) {
      unawaited(_buttons.setDeviceAction(DeviceAction.longPressEnd));
      return;
    }
    if (event is! PointerUpEvent || gesture.moved) return;
    switch (gesture.zoneAt(_downPosition)) {
      case WheelZone.center:
        unawaited(_buttons.setDeviceAction(DeviceAction.select));
      case WheelZone.menu:
        unawaited(_buttons.setDeviceAction(DeviceAction.menu));
      case WheelZone.next:
        unawaited(_buttons.setDeviceAction(DeviceAction.seekForward));
      case WheelZone.previous:
        unawaited(_buttons.setDeviceAction(DeviceAction.seekBackward));
      case WheelZone.playPause:
        unawaited(_buttons.playPauseButtonClick());
    }
  }

  void _onLongPress(WheelZone zone) {
    if (!mounted) return;
    _longPressed = true;
    switch (zone) {
      case WheelZone.center:
        unawaited(_buttons.setDeviceAction(DeviceAction.selectLongPress));
      case WheelZone.next:
        unawaited(_buttons.setDeviceAction(DeviceAction.seekForwardLongPress));
      case WheelZone.previous:
        unawaited(
          _buttons.setDeviceAction(DeviceAction.seekBackwardLongPress),
        );
      case WheelZone.menu:
        unawaited(_buttons.buttonPressVibrate());
        unawaited(_buttons.clickWheelSound());
        context.goNamed(Routes.menu.name);
        final splitView = ref.read(splitScreenViewControllerProvider);
        if (!splitView.isScreenVisible) unawaited(splitView.openSplitView());
      case WheelZone.playPause:
        break;
    }
  }

  @override
  void dispose() {
    _longPressTimer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final DeviceColor deviceColor = ref.watch(
      settingsPreferencesControllerProvider.select(
        (settings) => settings.deviceColor,
      ),
    );
    final deviceColorStyle = deviceColor.style;
    final clickWheelSize = ref.watch(
      settingsPreferencesControllerProvider.select(
        (settings) => settings.clickWheelSize,
      ),
    );
    final clickWheelSensitivity = ref.watch(
      settingsPreferencesControllerProvider.select(
        (settings) => settings.clickWheelSensitivity,
      ),
    );
    late final double clickWheelRadiusRatio;
    late final double selectButtonRadiusRatio;
    switch (clickWheelSize) {
      case ClickWheelSize.small:
        clickWheelRadiusRatio = Constants.deviceClickWheelSmallRadiusRatio;
        selectButtonRadiusRatio = Constants.deviceSelectButtonSmallRadiusRatio;
        break;
      case ClickWheelSize.medium:
        clickWheelRadiusRatio = Constants.deviceClickWheelMediumRadiusRatio;
        selectButtonRadiusRatio = Constants.deviceSelectButtonMediumRadiusRatio;
        break;
      case ClickWheelSize.large:
        clickWheelRadiusRatio = Constants.deviceClickWheelLargeRadiusRatio;
        selectButtonRadiusRatio = Constants.deviceSelectButtonLargeRadiusRatio;
        break;
    }

    final double stepRadians =
        switch (clickWheelSensitivity) {
          ClickWheelSensitivity.veryLow => 30,
          ClickWheelSensitivity.low => 24,
          ClickWheelSensitivity.medium => 18,
          ClickWheelSensitivity.high => 12,
        } *
        math.pi /
        180;

    return LayoutBuilder(
      builder: (context, constraints) {
        final double screenWidth = constraints.maxWidth + 40;

        return Listener(
          behavior: HitTestBehavior.opaque,
          onPointerDown: (event) => _onPointerDown(
            event,
            WheelGesture(
              diameter: screenWidth * clickWheelRadiusRatio,
              centerRadius: screenWidth * selectButtonRadiusRatio / 2,
              stepRadians: stepRadians,
            ),
          ),
          onPointerMove: _onPointerMove,
          onPointerUp: _onPointerUp,
          onPointerCancel: _onPointerUp,
          child: Container(
            height: screenWidth * clickWheelRadiusRatio,
            width: screenWidth * clickWheelRadiusRatio,
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: deviceColorStyle.controlBackgroundColor,
            ),
            clipBehavior: Clip.hardEdge,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                Expanded(
                  child: SizedBox(
                    child: ColoredBox(
                      color: deviceColorStyle.controlBackgroundColor,
                      child: Align(
                        alignment: Alignment.topCenter,
                        child: Text(
                          context.localization.menuButtonText,
                          key: menuButtonGlobalKey,
                          style: TextStyle(
                            color: deviceColorStyle.buttonAccentColor,
                            fontSize: 16,
                            fontWeight: FontWeight.bold,
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
                Row(
                  children: [
                    Expanded(
                      key: previousButtonGlobalKey,
                      child: SizedBox(
                        child: SizedBox(
                          height: screenWidth * 0.2175,
                          child: ColoredBox(
                            color: deviceColorStyle.controlBackgroundColor,
                            child: Align(
                              alignment: Alignment.centerLeft,
                              child: CustomPaint(
                                size: const Size(20, 10),
                                painter: PreviousButtonCustomPainter(
                                  color: deviceColorStyle.buttonIconColor,
                                ),
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                    SizedBox(
                      key: centerButtonGlobalKey,
                      child: SizedBox(
                        height: screenWidth * selectButtonRadiusRatio,
                        width: screenWidth * selectButtonRadiusRatio,
                        child: DecoratedBox(
                          decoration: BoxDecoration(
                            shape: BoxShape.circle,
                            border: Border.all(
                              color: deviceColorStyle.controlBorderColor,
                            ),
                            image: const DecorationImage(
                              image: AssetImage(Assets.noiseImage),
                              fit: BoxFit.cover,
                            ),
                            gradient: LinearGradient(
                              begin: Alignment.topCenter,
                              end: Alignment.bottomCenter,
                              colors:
                                  deviceColorStyle.innerButtonGradientColors,
                            ),
                          ),
                        ),
                      ),
                    ),
                    Expanded(
                      key: nextButtonGlobalKey,
                      child: SizedBox(
                        child: SizedBox(
                          height: screenWidth * selectButtonRadiusRatio,
                          child: ColoredBox(
                            color: deviceColorStyle.controlBackgroundColor,
                            child: Align(
                              alignment: Alignment.centerRight,
                              child: CustomPaint(
                                size: const Size(20, 10),
                                painter: NextButtonCustomPainter(
                                  color: deviceColorStyle.buttonIconColor,
                                ),
                              ),
                            ),
                          ),
                        ),
                      ),
                    ),
                  ],
                ),
                Expanded(
                  child: SizedBox(
                    child: ColoredBox(
                      color: deviceColorStyle.controlBackgroundColor,
                      child: Align(
                        alignment: Alignment.bottomCenter,
                        child: CustomPaint(
                          key: playPauseButtonGlobalKey,
                          size: const Size(26, 12),
                          painter: PlayPauseButtonCustomPainter(
                            color: deviceColorStyle.buttonIconColor,
                          ),
                        ),
                      ),
                    ),
                  ),
                ),
              ],
            ),
          ),
        );
      },
    );
  }
}
