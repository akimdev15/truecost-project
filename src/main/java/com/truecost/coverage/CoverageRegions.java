package com.truecost.coverage;

import com.truecost.persist.CoverageRegionRepository;
import com.truecost.persist.UnpricedFacilityRepository;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * The union of seeded coverage rectangles, which is the area where every tolled facility a route
 * could use is either seeded or nonexistent. Regions are read once on first use rather than at
 * boot so the API starts against an unseeded database, and a reseed takes effect on restart.
 */
@Component
public class CoverageRegions {

    private static final Logger log = LoggerFactory.getLogger(CoverageRegions.class);

    /**
     * How close a routed segment must pass to a facility's span point to count as crossing it. The
     * points sit on one carriageway, and twin spans and the opposite direction run within about 60 m.
     */
    static final double FACILITY_RADIUS_METERS = 100.0;

    private final Supplier<List<CoverageRegion>> source;
    private final Supplier<List<UnpricedFacility>> facilitySource;
    private volatile List<CoverageRegion> regions;
    private volatile List<UnpricedFacility> facilities;

    @Autowired
    public CoverageRegions(CoverageRegionRepository repository, UnpricedFacilityRepository facilityRepository) {
        this(() -> repository.findAll().stream()
                        .map(r -> new CoverageRegion(r.code(), r.name(), r.minLat(), r.minLng(), r.maxLat(), r.maxLng()))
                        .toList(),
                () -> facilityRepository.findAll().stream()
                        .map(f -> new UnpricedFacility(f.code(), f.name(), f.operator(), f.latitude(), f.longitude()))
                        .toList());
    }

    public static CoverageRegions of(List<CoverageRegion> fixed) {
        return new CoverageRegions(() -> fixed, List::of);
    }

    public static CoverageRegions of(List<CoverageRegion> fixed, List<UnpricedFacility> unpriced) {
        return new CoverageRegions(() -> fixed, () -> unpriced);
    }

    CoverageRegions(Supplier<List<CoverageRegion>> source) {
        this(source, List::of);
    }

    CoverageRegions(Supplier<List<CoverageRegion>> source, Supplier<List<UnpricedFacility>> facilitySource) {
        this.source = source;
        this.facilitySource = facilitySource;
    }

    /**
     * The unpriced facility a route segment passes over, if any. Distance is measured to the segment,
     * not only its end points, because a bridge span is often a single long segment in the route.
     */
    public Optional<UnpricedFacility> unpricedFacilityOn(double lat1, double lng1, double lat2, double lng2) {
        for (UnpricedFacility facility : loadedFacilities()) {
            if (distanceToSegmentMeters(facility.lat(), facility.lng(), lat1, lng1, lat2, lng2) <= FACILITY_RADIUS_METERS) {
                return Optional.of(facility);
            }
        }
        return Optional.empty();
    }

    /** Equirectangular projection around the point, accurate to well under a meter at these distances. */
    static double distanceToSegmentMeters(double pLat, double pLng, double aLat, double aLng, double bLat, double bLng) {
        double metersPerDegLat = 111_320.0;
        double metersPerDegLng = 111_320.0 * Math.cos(Math.toRadians(pLat));
        double ax = (aLng - pLng) * metersPerDegLng;
        double ay = (aLat - pLat) * metersPerDegLat;
        double bx = (bLng - pLng) * metersPerDegLng;
        double by = (bLat - pLat) * metersPerDegLat;
        double dx = bx - ax;
        double dy = by - ay;
        double lengthSquared = dx * dx + dy * dy;
        double t = lengthSquared == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / lengthSquared));
        double cx = ax + t * dx;
        double cy = ay + t * dy;
        return Math.sqrt(cx * cx + cy * cy);
    }

    public boolean contains(double lat, double lng) {
        for (CoverageRegion region : loaded()) {
            if (region.contains(lat, lng)) {
                return true;
            }
        }
        return false;
    }

    /**
     * An empty table is a deployment error, not an answer. Treating it as no coverage would reject
     * every trip with a misleading message, so it fails loudly and is retried on the next request.
     */
    /** An empty facility table is a valid answer, it means no unpriced facility is known. */
    private List<UnpricedFacility> loadedFacilities() {
        List<UnpricedFacility> current = facilities;
        if (current != null) {
            return current;
        }
        List<UnpricedFacility> fresh = facilitySource.get();
        facilities = fresh;
        log.info("unpriced facilities loaded, count={}", fresh.size());
        return fresh;
    }

    private List<CoverageRegion> loaded() {
        List<CoverageRegion> current = regions;
        if (current != null) {
            return current;
        }
        List<CoverageRegion> fresh = source.get();
        if (fresh.isEmpty()) {
            log.error("coverage_region table is empty, run the seed loader before serving trip plans");
            throw new IllegalStateException("no coverage regions seeded");
        }
        regions = fresh;
        log.info("coverage regions loaded, count={}", fresh.size());
        return fresh;
    }
}
