package az.bakuroses.zones;

public final class Geo {
  private static final double EARTH_RADIUS_KM = 6371;

  private Geo() {
  }

  public static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
    double dLat = ((lat2 - lat1) * Math.PI) / 180;
    double dLng = ((lng2 - lng1) * Math.PI) / 180;
    double a = Math.pow(Math.sin(dLat / 2), 2)
        + Math.cos((lat1 * Math.PI) / 180) * Math.cos((lat2 * Math.PI) / 180) * Math.pow(Math.sin(dLng / 2), 2);
    return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  }
}
