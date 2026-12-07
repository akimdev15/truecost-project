package com.truecost.coverage;

/** A tolled facility inside the coverage rectangles whose toll is not seeded, at a point on its span. */
public record UnpricedFacility(String code, String name, String operator, double lat, double lng) {
}
