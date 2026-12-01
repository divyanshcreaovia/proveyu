package com.proveyu.college.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.proveyu.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** The "same tier, higher CTC" rule belongs to the college that turns it on: another college's students keep their own rule. */
class SameTierPolicyIT extends IntegrationTestBase {

    /** A college with one student holding a 10 LPA offer (Dream tier) and a 14 LPA drive of the same tier (40% more). */
    private record Setup(String tpo, String student, String company, String drive, String collegeId) {}

    private Setup college(String tag) throws Exception {
        String tpo = registerCollege(tag);
        assertThat(put("/api/v1/college/settings/tiers", tpo, Map.of("tiers", List.of(
                Map.of("name", "Normal", "tierRank", 1, "minCtcLpa", 0),
                Map.of("name", "Dream", "tierRank", 2, "minCtcLpa", 8),
                Map.of("name", "Super", "tierRank", 3, "minCtcLpa", 20)))).status()).isEqualTo(200);
        String branch = addBranch(tpo, "CSE");
        String student = addStudent(tpo, branch, "R" + uid(), 8.5, 0).get("id").asText();
        String company = post("/api/v1/college/companies", tpo, Map.of("name", "Co " + uid())).data().get("id").asText();
        assertThat(post("/api/v1/college/offers", tpo, Map.of("studentId", student, "companyId", company, "roleTitle", "SDE", "ctcLpa", 10))
                .status()).isEqualTo(201);
        String next = post("/api/v1/college/companies", tpo, Map.of("name", "Next " + uid())).data().get("id").asText();
        String drive = post("/api/v1/college/drives", tpo, Map.of("companyId", next, "title", "Same tier drive", "roleTitle", "SDE",
                "driveType", "ON_CAMPUS", "ctcLpa", 14)).data().get("id").asText();
        return new Setup(tpo, student, next, drive, get("/api/v1/college/me", tpo).data().get("collegeId").asText());
    }

    private boolean eligible(Setup c) throws Exception {
        return get("/api/v1/college/drives/" + c.drive() + "/eligibility", c.tpo()).data().get("eligible").asInt() == 1;
    }

    private void sameTier(Setup c, Integer percent, Map<String, Object> extra) throws Exception {
        Map<String, Object> body = new HashMap<>(Map.of("policyMode", "TIER_UPGRADE", "maxOffers", 3, "upgradeMinHikePercent", 0,
                "blockAfterAccept", true));
        body.put("sameTierMinHikePercent", percent);
        body.putAll(extra);
        assertThat(put("/api/v1/college/settings/policy", c.tpo(), body).status()).isEqualTo(200);
    }

    private JsonNode storedPercent(Setup c) throws Exception {
        return get("/api/v1/college/settings/policy", c.tpo()).data().get("sameTierMinHikePercent");
    }

    private int offerStatus(Setup c) throws Exception {
        return post("/api/v1/college/offers", c.tpo(), Map.of("studentId", c.student(), "companyId", c.company(), "driveId", c.drive(),
                "roleTitle", "SDE", "ctcLpa", 14)).status();
    }

    @Test
    void theRuleAppliesOnlyToTheCollegeThatSetsIt() throws Exception {
        Setup a = college("sta"), b = college("stb");
        sameTier(a, null, Map.of());
        sameTier(b, null, Map.of());
        assertThat(eligible(a)).isFalse();
        assertThat(eligible(b)).isFalse();

        // A turns it on and even names B's college id: only A changes
        sameTier(a, 30, Map.of("collegeId", b.collegeId()));
        assertThat(eligible(a)).as("A: 40% more, needs 30%").isTrue();
        assertThat(eligible(b)).as("B never turned it on").isFalse();
        assertThat(storedPercent(b) == null || storedPercent(b).isNull()).isTrue();
        assertThat(offerStatus(b)).as("B cannot record the offer either").isEqualTo(422);

        // each college has its own percentage
        sameTier(b, 60, Map.of());
        assertThat(eligible(b)).as("B needs 60%, the drive pays 40% more").isFalse();
        assertThat(storedPercent(a).asDouble()).isEqualTo(30.0);
        assertThat(eligible(a)).isTrue();
        assertThat(offerStatus(a)).isEqualTo(201);

        // switching A off leaves B's value alone
        sameTier(a, null, Map.of());
        assertThat(storedPercent(b).asDouble()).isEqualTo(60.0);
    }
}
