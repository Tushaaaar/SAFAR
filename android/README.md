# Android tracking module
Package: `com.safar`

The activity and fragment provide a basic tracking screen. `LocationTrackingService`
is a foreground location service and requests updates at a 15-second interval.
The local Room queue stores pings when upload fails; `TrackingManager` sends batches.

Before running:
- Set a valid `BASE_URL` in `RetrofitClient`.
- Check runtime location and notification permissions on the device.
- Background location permission must be requested through the Android settings flow
  on supported Android versions; this starter does not silently bypass that flow.
- Add the Google Play services location dependency and ensure Google Play services
  are available on the test device.
