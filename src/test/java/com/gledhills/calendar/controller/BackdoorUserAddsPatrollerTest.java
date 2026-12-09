package com.gledhills.calendar.controller;

import com.gledhills.calendar.store.Roster;
import com.gledhills.calendar.utils.Logger;
import com.gledhills.calendar.utils.PatrolData;
import com.gledhills.calendar.utils.SessionData;
import com.gledhills.calendar.utils.SqlWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The backdoor login adding a patroller - which is how a brand new resort gets its first director,
 * since nobody is on its roster yet to sign in as one.
 *
 * <p>The Add Patroller form posts the logged-in id as {@code ID}, and the save's "the backdoor user
 * has no record of its own" guard matched that before the Add Patroller branch was reached. The
 * press of Create New Patroller was bounced back to the form, nothing written and nothing logged:
 * AltaSierra's first director, on 5 December 2026.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest
class BackdoorUserAddsPatrollerTest {

  /** Matches backDoorUser in credentials.properties; getMemberByID fakes a director for it. */
  private static final String BACKDOOR_ID = "sgled57";
  /** No Sample member has it; removed after every test. */
  private static final String NEW_ID = "990011";
  private static final String BROWSER =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 Chrome/120.0 Safari/537.36";

  @Autowired
  private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
  }

  @AfterEach
  void cleanUp() {
    withPatrolData((log, patrolData) -> {
      try {
        return SqlWriter.executeUpdate(log, patrolData.getConnection(),
                                       "removeBackdoorAddedTestMember",
                                       "DELETE FROM roster WHERE IDNumber = '" + NEW_ID + "'");
      }
      catch (Exception e) {
        throw new AssertionError("could not clean up the test member", e);
      }
    });
  }

  @Test
  void theBackdoorUserCanAddAPatroller() throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("loggedInUserId", BACKDOOR_ID);
    session.setAttribute("loggedInResort", "Sample");

    MvcResult result = mockMvc.perform(post("/UpdateInfo")
                                         .param("resort", "Sample")
                                         .param("ID", BACKDOOR_ID)
                                         .param("Purpose", "Add_Patroller")
                                         .param("idNumber", NEW_ID)
                                         .param("firstName", "Backdoor")
                                         .param("lastName", "Added")
                                         //as the real form posts them: Senior Alpine, Full Time, a director
                                         .param("classification", "SR")
                                         .param("commitment", "2")
                                         .param("director", "yes")
                                         .param("emergencyCallUp", "no")
                                         .param("teamLead", "0")
                                         .param("mentoring", "0")
                                         .header("User-Agent", BROWSER)
                                         .session(session))
                              .andReturn();

    Roster added = withPatrolData((log, patrolData) -> patrolData.getMemberByID(NEW_ID));
    assertNotNull(added, "the new patroller should be on the roster (status "
                           + result.getResponse().getStatus() + ", redirect "
                           + result.getResponse().getRedirectedUrl() + ")");
    assertEquals("Added", added.getLast());
    assertEquals(true, added.isDirector(), "added as a director, as a new resort's first member is");
  }

  private <T> T withPatrolData(BiFunction<Logger, PatrolData, T> work) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
    Logger log = new Logger(BackdoorUserAddsPatrollerTest.class, javaxRequest, "GET", "Sample", Logger.INFO);
    PatrolData patrolData = new PatrolData("Sample", new SessionData(javaxRequest, null, log), log);
    try {
      return work.apply(log, patrolData);
    }
    finally {
      patrolData.close();
    }
  }
}
