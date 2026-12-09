package wtf.beatrice.hubthat.update;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReleaseVersionTest {
    @Test
    void onlyReportsNumericallyNewerStableReleases() {
        assertFalse(ReleaseVersion.isNewerStable("v10.1.184", "10.1.198"));
        assertTrue(ReleaseVersion.isNewerStable("v10.1.200", "10.1.198"));
        assertTrue(ReleaseVersion.isNewerStable("10.10.0", "10.2.0"));
        assertFalse(ReleaseVersion.isNewerStable("v10.1.198", "10.1.198.0"));
    }

    @Test
    void ignoresPreReleasesAndBuildMetadataButAllowsUpdatingASnapshotToStable() {
        assertFalse(ReleaseVersion.isNewerStable("v11.0.0-rc.1", "10.1.198"));
        assertFalse(ReleaseVersion.isNewerStable("v10.1.198+build.2", "10.1.198+build.1"));
        assertTrue(ReleaseVersion.isNewerStable("v10.1.198", "10.1.198-SNAPSHOT"));
    }

    @Test
    void rejectsUnsupportedTagsWithoutAnException() {
        assertFalse(ReleaseVersion.isNewerStable(null, "10.1.198"));
        assertFalse(ReleaseVersion.isNewerStable("v11.0.0?redirect=example.org", "10.1.198"));
        assertFalse(ReleaseVersion.isNewerStable("v2147483648.0.0", "10.1.198"));
        assertFalse(ReleaseVersion.isNewerStable("v11.0.0", "test-build"));
    }
}
