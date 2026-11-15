package com.gledhills.calendar.controller;

import com.gledhills.calendar.store.Roster;
import com.gledhills.calendar.utils.Logger;
import com.gledhills.calendar.utils.PatrolData;
import com.gledhills.calendar.utils.SessionData;
import com.gledhills.calendar.utils.StaticUtils;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * A member id with stray whitespace must not half-work.
 *
 * <p>It did. MySQL's {@code =} ignores a trailing space on a VARCHAR, so an id typed as
 * {@code "222945 "} matched the roster and signed the member in - and then every later lookup
 * failed, because {@code getMemberByID} validates with a Java regex where the space is real. A
 * LeeCanyon patroller spent an evening logged in, name on screen, unable to take a shift: the
 * button did nothing and the log said "called getMemberByID with bogus memberID=[222945 ]".
 *
 * <p>So it is trimmed at both ends - where it is typed, and where it is used - because the two
 * are different bugs. Trimming only on entry leaves every session created before the fix broken;
 * trimming only on use leaves a padded id in the session and on every URL the site builds.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest
class MemberIdIsTrimmedTest {

  private static final String DIRECTOR_ID = "123456";
  private static final String BROWSER =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 Chrome/120.0 Safari/537.36";

  @Autowired
  private WebApplicationContext webApplicationContext;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
  }

  @Test
  void theHelperTrimsAndToleratesNull() {
    assertEquals("222945", StaticUtils.trimmed("222945 "));
    assertEquals("222945", StaticUtils.trimmed("  222945  "));
    assertEquals("222945", StaticUtils.trimmed("222945"));
    assertNull(StaticUtils.trimmed(null), "a null id must not throw");
  }

  /** The lookup that called a real member bogus. */
  @Test
  void aPaddedIdStillFindsTheMember() {
    withPatrolData(patrolData -> {
      Roster padded = patrolData.getMemberByID(DIRECTOR_ID + " ");
      assertNotNull(padded, "a trailing space must not make a real member unfindable");
      assertEquals(DIRECTOR_ID, padded.getID().trim());

      assertNotNull(patrolData.getMemberByID(" " + DIRECTOR_ID),
                    "nor a leading one");
    });
  }

  /** Genuinely bad ids are still refused - the trim must not widen what is accepted. */
  @Test
  void rubbishIsStillRejected() {
    withPatrolData(patrolData -> {
      assertNull(patrolData.getMemberByID("   "), "whitespace alone is not an id");
      assertNull(patrolData.getMemberByID("12"), "too short");
      assertNull(patrolData.getMemberByID("1' OR '1'='1"), "nor an injection attempt");
    });
  }

  /**
   * Signing in with a padded id puts the clean one in the session, so every page built from it
   * afterwards carries the id the rest of the site is keyed on.
   */
  @Test
  void signingInWithAPaddedIdStoresTheCleanOne() throws Exception {
    MvcResult result = mockMvc.perform(post("/LoginHelp")
                                         .param("resort", "Sample")
                                         .param("ID", DIRECTOR_ID + "  ")
                                         .param("Password", "patrolCalendar")
                                         .param("submit1", "Login")
                                         .header("User-Agent", BROWSER))
                              .andReturn();

    String redirect = result.getResponse().getRedirectedUrl();
    assertNotNull(redirect, "the padded id should still sign them in: "
      + result.getResponse().getContentAsString());
    assertEquals(DIRECTOR_ID,
                 result.getRequest().getSession().getAttribute("loggedInUserId"),
                 "the session must hold the trimmed id");
    assertEquals(-1, redirect.indexOf("ID=" + DIRECTOR_ID + " "),
                 "and no padded id may reach the next page's URL: " + redirect);
  }

  /**
   * A session created before this fix holds the padded id. Reading it back trimmed is what gets
   * those members working again without having to sign out and in.
   */
  @Test
  void aSessionAlreadyHoldingAPaddedIdReadsBackClean() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = new MockHttpSession();
    //exactly what the live session held
    session.setAttribute("loggedInUserId", "222945 ");
    session.setAttribute("loggedInResort", "LeeCanyon");
    request.setSession(session);

    javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
    Logger log = new Logger(MemberIdIsTrimmedTest.class, javaxRequest, "GET", "LeeCanyon",
                            Logger.INFO);

    assertEquals("222945", new SessionData(javaxRequest, null, log).getLoggedInUserId(),
                 "an id stored padded must read back clean");
  }

  private void withPatrolData(java.util.function.Consumer<PatrolData> work) {
    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("loggedInUserId", DIRECTOR_ID);
    session.setAttribute("loggedInResort", "Sample");
    request.setSession(session);
    javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
    Logger log = new Logger(MemberIdIsTrimmedTest.class, javaxRequest, "GET", "Sample", Logger.INFO);
    PatrolData patrolData = new PatrolData("Sample", new SessionData(javaxRequest, null, log), log);
    try {
      work.accept(patrolData);
    }
    finally {
      patrolData.close();
    }
  }
}
