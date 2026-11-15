package com.gledhills.calendar.utils;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Properties;

import org.apache.commons.codec.DecoderException;
import org.apache.commons.codec.binary.Hex;

/**
 * @author Steve Gledhill
 */

@SuppressWarnings("Since15")
public class SessionData {

  private static final Boolean DEBUG = false;
  private static final Boolean DEBUG_VERBOSE = false;

  public static final String CREDENTIALS_PROPERTIES_FILE = "/etc/patrolCalendar/credentials.properties";
  private static final String PROPERTIES_FILE = System.getProperty(
      "credentials.path", CREDENTIALS_PROPERTIES_FILE);
  //these fields should be defined in credentials.properties
  private static final String DB_USER_TAG = "dbUser";
  private static final String DB_PASSWORD_TAG = "dbPassword";
  private static final String SMTP_HOST_TAG = "smtpHost";
  private static final String POP_HOST_TAG = "popHost";
  private static final String EMAIL_USER_TAG = "emailUser";
  private static final String EMAIL_PASSWORD_TAG = "emailPassword";
  private static final String BACK_DOOR_USER_TAG = "backDoorUser";
  private static final String BACK_DOOR_PASSWORD_TAG = "backDoorPassword";
  private static final String LOGGED_IN_USER_ID_TAG = "loggedInUserId";
  private static final String LOGGED_IN_RESORT_TAG = "loggedInResort";
  private static final String AWS_ACCESS_KEY_ID_TAG = "AWSAccessKeyId";
  private static final String AWS_SECRET_KEY_TAG = "AWSSecretKey";
  private static final String SALT_TAG = "salt";
  private static final String COOKIE_SIGNING_KEY_TAG = "cookieSigningKey";
  private static final String LOCKER_ROOM_API_KEY_TAG = "lockerRoomApiKey";

  //don't store in session.  Afraid user may be able to see session data
  private String dbUser;
  private String dbPassword;
  private String smtpHost;
  private String popHost;
  private String emailUser;
  private String emailPassword;
  private String backDoorUser;
  private String backDoorPassword;
  private String AWSAccessKeyId;
  private String AWSSecretKey;
  private final HttpSession session;
  private final HttpServletRequest request;
  private Logger LOG;


  public SessionData(HttpServletRequest request, PrintWriter out, Logger LOG) {
    this.request = request;
    this.session = request.getSession();
    this.LOG = LOG;
    getLoggedInUserId(); //todo hack just to dump loggedInUserId
    readCredentialPropertiesFile(new Properties(), out);
  }

  public SessionData(Properties properties,
                     PrintWriter out) {  //called ONLY by DailyReminder (there is no http request)
    this.session = null;
    this.request = null;
    // methodType "DailyReminder" tells Logger this has no HTTP request by design (see Logger.<init>)
    this.LOG = new Logger(SessionData.class, null, "DailyReminder", "DailyReminder", Logger.INFO);
    readCredentialPropertiesFile(properties, out);
  }

  private void readCredentialPropertiesFile(Properties properties, PrintWriter out) {
    if (!loadPropertiesFile(properties, out)) {
      return;
    }
    dbUser = properties.getProperty(DB_USER_TAG, "");
    dbPassword = properties.getProperty(DB_PASSWORD_TAG, "");
    smtpHost = properties.getProperty(SMTP_HOST_TAG, "");
    popHost = properties.getProperty(POP_HOST_TAG, "");
    emailUser = properties.getProperty(EMAIL_USER_TAG, "");
    emailPassword = properties.getProperty(EMAIL_PASSWORD_TAG, "");
    backDoorUser = properties.getProperty(BACK_DOOR_USER_TAG, "");
    backDoorPassword = properties.getProperty(BACK_DOOR_PASSWORD_TAG, "");
    AWSAccessKeyId = properties.getProperty(AWS_ACCESS_KEY_ID_TAG, "");
    AWSSecretKey = properties.getProperty(AWS_SECRET_KEY_TAG, "");

    if (dbUser.isEmpty() || dbPassword.isEmpty()) {
      out.println("ERROR, could not read user information from properties file.");
      return;
    }

    //write to Tomcat logs, never to screen
    debugVerboseOut(DB_USER_TAG + "=" + dbUser);
    debugVerboseOut(DB_PASSWORD_TAG + "=" + dbPassword);
    debugVerboseOut(SMTP_HOST_TAG + "=" + smtpHost);
    debugVerboseOut(POP_HOST_TAG + "=" + popHost);
    debugVerboseOut(EMAIL_USER_TAG + "=" + emailUser);
    debugVerboseOut(EMAIL_PASSWORD_TAG + "=" + emailPassword);
    debugVerboseOut(BACK_DOOR_USER_TAG + "=" + backDoorUser);
    debugVerboseOut(BACK_DOOR_PASSWORD_TAG + "=" + backDoorPassword);
    debugVerboseOut(AWS_ACCESS_KEY_ID_TAG + "=" + AWSAccessKeyId.substring(0, 4) + "....");
    debugVerboseOut(AWS_SECRET_KEY_TAG + "=" + AWSSecretKey.substring(0, 4) + "....");
  }

  private boolean loadPropertiesFile(Properties properties, PrintWriter out) {
    try (FileInputStream inStream = new FileInputStream(PROPERTIES_FILE)) {
      LOG.debug("reading SessionData properties file from disk.");
      properties.load(inStream);
    }
    catch (IOException e) {
      if (out != null) {
        LOG.error("ERROR, could not open properties file: " + CREDENTIALS_PROPERTIES_FILE);
      }
      return false;
    }

    return true; //successful
  }

  public String getDbUser() {
    return dbUser;
  }

  public String getDbPassword() {
    return dbPassword;
  }

  public String getSmtpHost() {
    return smtpHost;
  }

  public String getPopHost() {
    return popHost;
  }

  public String getEmailUser() {
    return emailUser;
  }

  public String getEmailPassword() {
    return emailPassword;
  }

  @SuppressWarnings("unused")
  public String getBackDoorUser() {
    return backDoorUser;
  }

  @SuppressWarnings("unused")
  public String getBackDoorPassword() {
    return backDoorPassword;
  }

  public String getAWSAccessKeyId() {
    return AWSAccessKeyId;
  }

  public String getAWSSecretKey() {
    return AWSSecretKey;
  }

  public void setLoggedInUserId(String loggedInUserId) {
    //trimmed here as well as at the login form, so nothing that reaches the session by another
    //route - the remember-me cookie, an ID on a query string - can store a padded id either
    String trimmed = StaticUtils.trimmed(loggedInUserId);
    debugOut("SessionData.setLoggedInUserId=" + trimmed);
    if (session != null) {
      session.setAttribute(LOGGED_IN_USER_ID_TAG, trimmed);
    }
  }

  public void clearLoggedInUserId() {
    debugOut("SessionData.clearLoggedInUserId()");
    if (session != null) {
      session.removeAttribute(LOGGED_IN_USER_ID_TAG);
    }
  }

  public void clearLoggedInResort() {
    debugOut("SessionData.clearLoggedInResort()");
    if (session != null) {
      session.removeAttribute(LOGGED_IN_RESORT_TAG);
    }
  }

  public String getLoggedInUserId() {
    if (session == null) {
      debugOut("SessionData.getLoggedInUserId failed, session = null");
      return null;
    }
    //read side trimmed too: a session created before this fix still holds the padded id, and
    //those members would otherwise stay broken until they happened to sign out and back in
    String userId = StaticUtils.trimmed((String) session.getAttribute(LOGGED_IN_USER_ID_TAG));
    debugOut("SessionData.getLoggedInUserId=" + userId);
    return userId;
  }

  public void setLoggedInResort(String loggedInResort) {
    debugOut("SessionData.setLoggedInResort=" + loggedInResort);
    if (session != null) {
      session.setAttribute(LOGGED_IN_RESORT_TAG, loggedInResort);
    }
  }

  public String getLoggedInResort() {
    if (session == null) {
      return null;
    }
    String resort = (String) session.getAttribute(LOGGED_IN_RESORT_TAG);
    debugOut("SessionData.getLoggedInResort=" + resort);
    return resort;
  }

  public boolean isLoggedIntoAnotherResort(String resortParameter) {
    if (session == null) {
      return true;
    }
    String resort = (String) session.getAttribute(LOGGED_IN_RESORT_TAG);
    boolean isLoggedIn = resort != null && !resort.equals(resortParameter);
    debugOut("isLoggedIntoAnotherResort = (" + isLoggedIn + " ), resort=(" + resort + "), resortParameter=(" +
               resortParameter + ")");
    return isLoggedIn;
  }

  public Logger getLOG() {
    return LOG;
  }

  private void debugOut(String msg) {
    if (DEBUG && LOG != null) {
      LOG.info("DEBUG-SessionData: " + msg);
    }
  }

  private void debugVerboseOut(String msg) {
    if (DEBUG_VERBOSE) {
      LOG.info("DEBUG_VERBOSE-SessionData: " + msg);
    }
  }

  public HttpServletRequest getRequest() {
    return request;
  }

  /**
   * Key used to sign the long lived login cookie (see {@link AuthCookie}).
   * <p>
   * Prefers a dedicated 'cookieSigningKey' entry in credentials.properties; falls back to the existing
   * 'salt' entry so that no deployment change is needed to close the cookie forgery hole.  Returns null
   * when neither is present, which makes cookie login fail closed rather than accept unsigned values.
   */
  public byte[] readCookieSigningKey() {
    Properties properties = new Properties();
    if (!loadPropertiesFile(properties, null)) {
      LOG.error("could not read properties file, cookie signing key unavailable");
      return null;
    }
    String hexKey = properties.getProperty(COOKIE_SIGNING_KEY_TAG, "");
    if (hexKey.isEmpty()) {
      hexKey = properties.getProperty(SALT_TAG, "");
    }
    if (hexKey.isEmpty()) {
      LOG.error("neither '" + COOKIE_SIGNING_KEY_TAG + "' nor '" + SALT_TAG + "' is set, cookie login disabled");
      return null;
    }
    try {
      return Hex.decodeHex(hexKey);
    }
    catch (DecoderException e) {
      LOG.error("could not decode '" + COOKIE_SIGNING_KEY_TAG + "', cookie login disabled");
      return null;
    }
  }

  /**
   * Shared secret the locker-room software presents in the X-Locker-Key header
   * (see {@link com.gledhills.calendar.controller.LockerRoomApiController}).
   * <p>
   * Returns null when 'lockerRoomApiKey' is absent from credentials.properties, which makes the
   * endpoint fail closed - an unconfigured server refuses the request rather than serving today's
   * roster to anyone who asks. Unlike the cookie key there is no fallback to 'salt': this secret is
   * copied onto a machine at the mountain, so it should be separately revocable.
   */
  public String readLockerRoomApiKey() {
    Properties properties = new Properties();
    if (!loadPropertiesFile(properties, null)) {
      LOG.error("could not read properties file, locker room API key unavailable");
      return null;
    }
    String key = properties.getProperty(LOCKER_ROOM_API_KEY_TAG, "");
    if (key.isEmpty()) {
      return null;
    }
    return key;
  }

  public byte[] readSalt() {
    Properties properties = new Properties();
    if (!loadPropertiesFile(properties, null)) {
      System.out.println("failed to read properties file");
      System.exit(1);
    }
    String saltString = properties.getProperty(SALT_TAG, "");
    if (saltString.isEmpty()) {
      System.out.println("failed to read 'salt' array");
      System.exit(1);
    }
    try {
      return Hex.decodeHex(saltString);
    }
    catch (DecoderException e) {
      System.out.println("failed to convert 'salt' array");
      System.exit(1);
    }
    System.out.println("failed to convert 'salt' array");
    System.exit(1);
    return null;
  }
}
