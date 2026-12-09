package com.gledhills.calendar.controller;

import com.gledhills.calendar.utils.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.gledhills.calendar.store.CalendarFeedToken;
import com.gledhills.calendar.store.DirectorSettings;
import com.gledhills.calendar.store.Roster;
import com.gledhills.calendar.utils.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Controller
public class UpdateInfoController {

    private static final Pattern PHONE_PATTERN = Pattern.compile("\\d{3}-\\d{3}-\\d{4}");

    /**
     * Blank is valid (phone is optional); otherwise must match 999-999-9999.
     */
    private static boolean isValidPhoneFormat(String phone) {
        return phone == null || phone.trim().isEmpty() || PHONE_PATTERN.matcher(phone.trim()).matches();
    }

    /**
     * Model class for member update form binding.
     * Contains 15 editable fields from the roster.
     */
    public static class MemberUpdateForm {
        @NotBlank(message = "First name is required")
        private String firstName;

        @NotBlank(message = "Last name is required")
        private String lastName;

        private String spouse;
        private String address;
        private String city;
        private String state;
        private String zipCode;
        private String homePhone;
        private String workPhone;
        private String cellPhone;
        private String pager;

        @Email(message = "Invalid email format")
        private String email;

        private String emergencyCallUp;
        private String substituteList;
        @Size(max = Roster.MAX_PASSWORD_LENGTH,
              message = "Password must be " + Roster.MAX_PASSWORD_LENGTH + " characters or fewer")
        private String password;
        private String idNumber; // For setNewID functionality

        // Director-editable fields
        private String classification;
        private String commitment;
        private boolean instructorOEC;
        private boolean instructorCPR;
        private boolean instructorSki;
        private boolean instructorToboggan;
        private boolean instructorSnowboard;
        private String director;
        private String teamLead;
        private String mentoring;
        private String comments;

        // No-arg constructor
        public MemberUpdateForm() {
        }

        // All-args constructor
        public MemberUpdateForm(String firstName, String lastName, String spouse, String address,
                                String city, String state, String zipCode, String homePhone,
                                String workPhone, String cellPhone, String pager, String email,
                                String emergencyCallUp, String substituteList) {
            this.firstName = firstName;
            this.lastName = lastName;
            this.spouse = spouse;
            this.address = address;
            this.city = city;
            this.state = state;
            this.zipCode = zipCode;
            this.homePhone = homePhone;
            this.workPhone = workPhone;
            this.cellPhone = cellPhone;
            this.pager = pager;
            this.email = email;
            this.emergencyCallUp = emergencyCallUp;
            this.substituteList = substituteList;
            this.password = "";
        }

        // Getters and setters
        public String getFirstName() {
            return firstName;
        }

        public void setFirstName(String firstName) {
            this.firstName = firstName;
        }

        public String getLastName() {
            return lastName;
        }

        public void setLastName(String lastName) {
            this.lastName = lastName;
        }

        public String getSpouse() {
            return spouse;
        }

        public void setSpouse(String spouse) {
            this.spouse = spouse;
        }

        public String getAddress() {
            return address;
        }

        public void setAddress(String address) {
            this.address = address;
        }

        public String getCity() {
            return city;
        }

        public void setCity(String city) {
            this.city = city;
        }

        public String getState() {
            return state;
        }

        public void setState(String state) {
            this.state = state;
        }

        public String getZipCode() {
            return zipCode;
        }

        public void setZipCode(String zipCode) {
            this.zipCode = zipCode;
        }

        public String getHomePhone() {
            return homePhone;
        }

        public void setHomePhone(String homePhone) {
            this.homePhone = homePhone;
        }

        public String getWorkPhone() {
            return workPhone;
        }

        public void setWorkPhone(String workPhone) {
            this.workPhone = workPhone;
        }

        public String getCellPhone() {
            return cellPhone;
        }

        public void setCellPhone(String cellPhone) {
            this.cellPhone = cellPhone;
        }

        public String getPager() {
            return pager;
        }

        public void setPager(String pager) {
            this.pager = pager;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getEmergencyCallUp() {
            return emergencyCallUp;
        }

        public void setEmergencyCallUp(String emergencyCallUp) {
            this.emergencyCallUp = emergencyCallUp;
        }

        public String getSubstituteList() {
            return substituteList;
        }

        public void setSubstituteList(String substituteList) {
            this.substituteList = substituteList;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }

        public String getIdNumber() {
            return idNumber;
        }

        public void setIdNumber(String idNumber) {
            this.idNumber = idNumber;
        }

        public String getClassification() { return classification; }
        public void setClassification(String classification) { this.classification = classification; }

        public String getCommitment() { return commitment; }
        public void setCommitment(String commitment) { this.commitment = commitment; }

        public boolean isInstructorOEC() { return instructorOEC; }
        public void setInstructorOEC(boolean instructorOEC) { this.instructorOEC = instructorOEC; }

        public boolean isInstructorCPR() { return instructorCPR; }
        public void setInstructorCPR(boolean instructorCPR) { this.instructorCPR = instructorCPR; }

        public boolean isInstructorSki() { return instructorSki; }
        public void setInstructorSki(boolean instructorSki) { this.instructorSki = instructorSki; }

        public boolean isInstructorToboggan() { return instructorToboggan; }
        public void setInstructorToboggan(boolean instructorToboggan) { this.instructorToboggan = instructorToboggan; }

        public boolean isInstructorSnowboard() { return instructorSnowboard; }
        public void setInstructorSnowboard(boolean instructorSnowboard) { this.instructorSnowboard = instructorSnowboard; }

        public String getDirector() { return director; }
        public void setDirector(String director) { this.director = director; }

        public String getTeamLead() { return teamLead; }
        public void setTeamLead(String teamLead) { this.teamLead = teamLead; }

        public String getMentoring() { return mentoring; }
        public void setMentoring(String mentoring) { this.mentoring = mentoring; }

        public String getComments() { return comments; }
        public void setComments(String comments) { this.comments = comments; }

        /**
         * Create MemberUpdateForm populated from Roster object.
         * Uses Roster field constants to extract data from memberData array.
         */
        public static MemberUpdateForm populateFromRoster(Roster roster) {
            if (roster == null || roster.memberData == null) {
                return new MemberUpdateForm();
            }

            MemberUpdateForm form = new MemberUpdateForm();
            form.setFirstName(roster.memberData[Roster.FIRST]);
            form.setLastName(roster.memberData[Roster.LAST]);
            form.setSpouse(roster.memberData[Roster.SPOUSE]);
            form.setAddress(roster.memberData[Roster.ADDRESS]);
            form.setCity(roster.memberData[Roster.CITY]);
            form.setState(roster.memberData[Roster.STATE]);
            form.setZipCode(roster.memberData[Roster.ZIPCODE]);
            form.setHomePhone(roster.memberData[Roster.HOMEPHONE]);
            form.setWorkPhone(roster.memberData[Roster.WORKPHONE]);
            form.setCellPhone(roster.memberData[Roster.CELLPHONE]);
            form.setPager(roster.memberData[Roster.PAGER]);
            form.setEmail(roster.memberData[Roster.EMAIL]);
            form.setEmergencyCallUp(roster.memberData[Roster.EMERGENCY]);
            //The form's select offers only Y and N. Any other stored value (blank, null, "n ", "1",
            //older free text) matches neither option, so the browser fell back to the first one
            //and the record said "Yes" for a member SubList - which asks isOnSubstituteList() -
            //correctly leaves off. Show the answer the rule gives, so the two cannot disagree.
            form.setSubstituteList(roster.isOnSubstituteList() ? "Y" : "N");
            form.setPassword(""); // Never populate password from database
            form.setIdNumber(roster.memberData[Roster.ID_NUM]); // For setNewID functionality

            // Director-editable fields
            form.setClassification(roster.memberData[Roster.CLASSIFICATION]);
            form.setCommitment(roster.memberData[Roster.COMMITMENT]);
            try {
                int instructorBits = Integer.parseInt(roster.memberData[Roster.INSTRUCTOR]);
                form.setInstructorOEC((instructorBits & 1) != 0);
                form.setInstructorCPR((instructorBits & 2) != 0);
                form.setInstructorSki((instructorBits & 4) != 0);
                form.setInstructorToboggan((instructorBits & 8) != 0);
                form.setInstructorSnowboard((instructorBits & 16) != 0);
            } catch (NumberFormatException ignored) {
            }
            String dir = roster.memberData[Roster.DIRECTOR];
            form.setDirector((dir != null) ? dir : "");
            form.setTeamLead(roster.memberData[Roster.TEAM_LEAD]);
            form.setMentoring(roster.memberData[Roster.MENTORING]);
            form.setComments(roster.memberData[Roster.COMMENTS]);

            return form;
        }

        /**
         * Apply form data to Roster object for database update.
         * Handles null values by converting to empty strings.
         * Password is only updated if non-blank (hashed with SaltUtils).
         * Director-only fields (classification, commitment, instructor) are only applied when isDirector is true.
         *
         * @param roster Roster object to update
         * @param sessionData SessionData for password hashing
         * @param LOG Logger for error reporting
         * @param isDirector Whether the logged-in user is a director
         */
        public void applyToRoster(Roster roster, SessionData sessionData, Logger LOG, boolean isDirector) {
            if (roster == null || roster.memberData == null) {
                return;
            }

            // Copy all form fields to roster.memberData array, handling nulls
            roster.memberData[Roster.FIRST] = (firstName != null) ? firstName : "";
            roster.memberData[Roster.LAST] = (lastName != null) ? lastName : "";
            roster.memberData[Roster.SPOUSE] = (spouse != null) ? spouse : "";
            roster.memberData[Roster.ADDRESS] = (address != null) ? address : "";
            roster.memberData[Roster.CITY] = (city != null) ? city : "";
            roster.memberData[Roster.STATE] = (state != null) ? state : "";
            roster.memberData[Roster.ZIPCODE] = (zipCode != null) ? zipCode : "";
            roster.memberData[Roster.HOMEPHONE] = (homePhone != null) ? homePhone : "";
            roster.memberData[Roster.WORKPHONE] = (workPhone != null) ? workPhone : "";
            roster.memberData[Roster.CELLPHONE] = (cellPhone != null) ? cellPhone : "";
            roster.memberData[Roster.PAGER] = (pager != null) ? pager : "";
            roster.memberData[Roster.EMAIL] = (email != null) ? email : "";
            roster.memberData[Roster.EMERGENCY] = (emergencyCallUp != null) ? emergencyCallUp : "";
            roster.memberData[Roster.SUB] = (substituteList != null) ? substituteList : "";

            // ID Number: update for setNewID functionality
            if (idNumber != null && !idNumber.trim().isEmpty()) {
                roster.memberData[Roster.ID_NUM] = idNumber;
            }

            // Password: only update if non-blank.
            // Set the plain-text PASSWORD field so Roster's SQL builder detects the change
            // and writes both password and the SHA-512 hash into newPassword.
            //
            // Length is checked here rather than left to MySQL: the column was varchar(16), and
            // an over-long password failed the UPDATE that carries EVERY field on this form - the
            // member lost their address change, their phone number and their classification along
            // with the password, and was told only "Database error: Failed to update profile".
            if (password != null && !password.trim().isEmpty()) {
                roster.memberData[Roster.PASSWORD] = password;
            }

            // Director-only fields
            if (isDirector) {
                if (classification != null && !classification.trim().isEmpty()) {
                    roster.memberData[Roster.CLASSIFICATION] = classification;
                }
                if (commitment != null && !commitment.trim().isEmpty()) {
                    roster.memberData[Roster.COMMITMENT] = commitment;
                }
                int bits = (instructorOEC ? 1 : 0) | (instructorCPR ? 2 : 0)
                         | (instructorSki ? 4 : 0) | (instructorToboggan ? 8 : 0)
                         | (instructorSnowboard ? 16 : 0);
                roster.memberData[Roster.INSTRUCTOR] = String.valueOf(bits);
                if (director != null) {
                    roster.memberData[Roster.DIRECTOR] = director;
                }
                if (teamLead != null) {
                    roster.memberData[Roster.TEAM_LEAD] = teamLead;
                }
                if (mentoring != null) {
                    roster.memberData[Roster.MENTORING] = mentoring;
                }
                roster.memberData[Roster.COMMENTS] = (comments != null) ? comments : "";
            }
        }

        // Keep old signature for backward compat with setNewID / addPatroller paths
        public void applyToRoster(Roster roster, SessionData sessionData, Logger LOG) {
            applyToRoster(roster, sessionData, LOG, false);
        }
    }

    /**
     * Convert commitment code to display label.
     * @param value "2"=Full Time, "1"=Part Time, else=Inactive
     */
    private String getCommitmentLabel(String value) {
        if (value == null) {
            return "Inactive";
        }
        return Roster.getCommitmentString(value);
    }

    /**
     * Convert instructor bit flags to a plain-text certification list.
     *
     * Deliberately not Roster.getInstructorString: that one prefixes the literal "&nbsp;"
     * for the legacy servlets, which wrote it straight into the HTML stream. Thymeleaf's
     * th:text escapes its value, so the entity would show up on the page as text.
     *
     * @param value Bit flags: 1=OEC, 2=CPR, 4=Ski, 8=Toboggan, 16=Snowboard
     */
    private String getInstructorLabel(String value) {
        return Roster.getInstructorLabel(value);
    }

    /**
     * Convert classification code to full name.
     * Uses Roster's getFullClassification method.
     * @param member Roster object with classification data
     */
    private String getClassificationLabel(Roster member) {
        if (member == null) {
            return "";
        }
        String fullClassification = member.getFullClassification();
        return fullClassification != null ? fullClassification : "";
    }

    /**
     * True when the logged-in member holds the director flag.
     * <p>
     * Being authenticated is not enough to act on someone else's record: every page here takes the
     * member to operate on from a request parameter, so without this check any member could edit,
     * rename, re-ID or delete any other member simply by changing that parameter.
     */
    private static boolean isLoggedInUserADirector(PatrolData patrolData, String loggedInUserId) {
        if (loggedInUserId == null) {
            return false;
        }
        Roster loggedInMember = patrolData.getMemberByID(loggedInUserId);
        return loggedInMember != null && loggedInMember.isDirector();
    }

    /**
     * Refuse the request unless the logged-in member is a director.  Returns true when the caller
     * should stop - the 403 has already been sent.
     */
    private static boolean rejectIfNotDirector(HttpServletResponse response, PatrolData patrolData,
                                               String loggedInUserId, String action, Logger LOG) throws IOException {
        if (isLoggedInUserADirector(patrolData, loggedInUserId)) {
            return false;
        }
        LOG.error("DENIED " + action + ": member " + loggedInUserId + " is not a director");
        response.sendError(403, "Directors only");
        return true;
    }

    /**
     * Defaults for the flags update-info.html branches on. Spring runs this before the handler, so
     * a path that sets one overrides the default and a path that does not still yields a boolean.
     *
     * The template combines these with "or" - {@code ${isDirector or isAddPatroller}} - and SpEL
     * throws "cannot convert from null to boolean" on a null operand rather than treating it as
     * false - and it checks the left operand before short-circuiting, so a null isDirector throws
     * even when isAddPatroller is true. This controller renders the form from thirteen places and
     * seven of them omit isDirector, all error re-renders: the Add New Patroller bounces (missing
     * id, bad phone, duplicate id), the Change ID Number clash, and the "member not found" arms.
     * One of those took a director to a 500 in production. Defaulting here fixes every path at
     * once, including ones added later.
     */
    @ModelAttribute
    void defaultTemplateFlags(Model model) {
        model.addAttribute("isBackdoorUser", false);
        model.addAttribute("isDirector", false);
        model.addAttribute("isAddPatroller", false);
        model.addAttribute("isSetNewID", false);
        model.addAttribute("isEditPatroller", false);
    }

    @GetMapping("/UpdateInfo")
    public String showUpdateForm(HttpServletRequest request, HttpServletResponse response,
                                 Model model) throws IOException {
        // 1. Read resort and ID parameters
        String resort = request.getParameter("resort");
        String patrollerId = request.getParameter("ID");

        // 2. Use ServletAdapter for legacy code compatibility
        javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
        javax.servlet.http.HttpServletResponse javaxResponse = ServletAdapter.toJavaxResponse(response);
        Logger LOG = new Logger(UpdateInfoController.class, javaxRequest, "GET", resort, Logger.INFO);

        // 3. Validate resort
        if (!PatrolData.isValidResort(resort)) {
            response.sendError(400, "Resort not found: " + resort);
            return null;
        }

        // 4. Initialize session and patrol data
        SessionData sessionData = new SessionData(javaxRequest, null, LOG);
        PatrolData patrolData = new PatrolData(resort, sessionData, LOG);

        try {
            // 5. Validate credentials
            ValidateCredentialsRedirectIfNeeded credentials =
                new ValidateCredentialsRedirectIfNeeded(
                    sessionData, javaxRequest, javaxResponse,
                    "UpdateInfo", patrolData, LOG);

            if (credentials.hasInvalidCredentials()) {
                return null; // Redirect already sent
            }

            // 6. Get logged-in user info
            String loggedInUserId = sessionData.getLoggedInUserId();

            // Determine if logged-in user is a director
            Roster loggedInMember = patrolData.getMemberByID(loggedInUserId);
            boolean isDirector = loggedInMember != null && loggedInMember.isDirector();

            // Check if editing another patroller (director function)
            String editID = request.getParameter("EditID");
            String purpose = request.getParameter("Purpose");
            boolean isSetNewID = "setNewID".equals(purpose);
            boolean isAddPatroller = "Add_Patroller".equals(purpose);
            boolean isEditPatroller = "Edit_Patroller".equals(purpose);
            String oldMemberID = null;

            if (isAddPatroller) {
                // Director is adding a new patroller - show empty form
                if (rejectIfNotDirector(response, patrolData, loggedInUserId, "Add_Patroller form", LOG)) {
                    return null;
                }
                return showAddPatrollerForm(resort, loggedInUserId, patrolData, model, LOG);
            } else if (editID != null && ("Edit_Patroller".equals(purpose) || isSetNewID)) {
                // Director is editing another patroller or changing ID.
                // Without this check any member could read another member's full record - including
                // home address, phone numbers and director-only private comments - via EditID.
                if (!editID.equals(loggedInUserId) &&
                    rejectIfNotDirector(response, patrolData, loggedInUserId, "view member " + editID, LOG)) {
                    return null;
                }
                patrollerId = editID;
                if (isSetNewID) {
                    oldMemberID = editID; // Store for later use
                }
            } else {
                // User is editing their own profile
                patrollerId = loggedInUserId;
            }

            // 7. Check for backdoor user.
            // Only when they are looking at their own record: the backdoor id has no roster row of
            // its own, so there is nothing to draw a form from. Editing somebody else is a real
            // request and has to fall through - getMemberByID hands the backdoor user a synthetic
            // director, so the check above already let them past. Short-circuiting here regardless
            // is what rendered "Personal Information for: null" over "Have a great day" when a
            // backdoor login opened Edit_Patroller on a member.
            boolean isBackdoorUser = loggedInUserId.equalsIgnoreCase(sessionData.getBackDoorUser());
            boolean viewingOwnBackdoorRecord =
                isBackdoorUser && loggedInUserId.equalsIgnoreCase(patrollerId);

            if (viewingOwnBackdoorRecord) {
                // Backdoor user - show friendly message
                model.addAttribute("resort", resort);
                model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
                model.addAttribute("patrollerId", patrollerId);
                model.addAttribute("memberName", loggedInUserId);   //or the heading reads "null"
                model.addAttribute("isBackdoorUser", true);
                model.addAttribute("isAddPatroller", false);

                // Add resort metadata for header
                ResortData resortData = PatrolData.getResortInfo(resort);
                if (resortData != null) {
                    model.addAttribute("resortUrl", resortData.getResortURL());
                    model.addAttribute("resortImage", resortData.getResortImage());
                    model.addAttribute("resortImgHeight", resortData.getImageHeight());
                }

                return "update-info";
            }

            // 8. Load member data
            Roster member = patrolData.getMemberByID(patrollerId);
            if (member == null) {
                model.addAttribute("resort", resort);
                model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
                model.addAttribute("patrollerId", patrollerId);
                model.addAttribute("errorMessage", "Member not found: " + patrollerId);
                //without this the heading renders "Personal Information for: null"
                model.addAttribute("memberName", patrollerId);
                // update-info.html is bound with th:object="${memberForm}"; without one
                // #fields.hasAnyErrors() throws "Neither BindingResult nor plain target
                // object for bean name 'memberForm'" and the page 500s instead of
                // showing this message.
                model.addAttribute("memberForm", new MemberUpdateForm());
                model.addAttribute("isBackdoorUser", false);
                model.addAttribute("isAddPatroller", false);

                // Add resort metadata for header
                ResortData resortData = PatrolData.getResortInfo(resort);
                if (resortData != null) {
                    model.addAttribute("resortUrl", resortData.getResortURL());
                    model.addAttribute("resortImage", resortData.getResortImage());
                    model.addAttribute("resortImgHeight", resortData.getImageHeight());
                }

                return "update-info";
            }

            // 9. Populate form from member data
            MemberUpdateForm memberForm = MemberUpdateForm.populateFromRoster(member);

            // 10. Add model attributes for template
            model.addAttribute("resort", resort);
            model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
            model.addAttribute("patrollerId", loggedInUserId); // For header navigation
            model.addAttribute("editingPatrollerId", patrollerId); // The ID being edited
            model.addAttribute("memberName", member.getFullName());
            model.addAttribute("isBackdoorUser", false);
            model.addAttribute("isAddPatroller", false);
            model.addAttribute("isDirector", isDirector);
            model.addAttribute("memberForm", memberForm);
            model.addAttribute("isSetNewID", isSetNewID);
            model.addAttribute("isAddPatroller", false);
            // the form posts this back so the save knows to return to the Directors page
            model.addAttribute("isEditPatroller", isEditPatroller);
            model.addAttribute("oldMemberID", oldMemberID);

            // 11. Add read-only display attributes (converted to labels)
            model.addAttribute("idNumber", member.memberData[Roster.ID_NUM]);
            model.addAttribute("classification", getClassificationLabel(member));
            model.addAttribute("commitment", getCommitmentLabel(member.memberData[Roster.COMMITMENT]));
            model.addAttribute("instructor", getInstructorLabel(member.memberData[Roster.INSTRUCTOR]));
            model.addAttribute("lastUpdated", member.memberData[Roster.LAST_UPDATED]);

            // 12. Add hidden field values to preserve read-only data
            model.addAttribute("hiddenClassification", member.memberData[Roster.CLASSIFICATION]);
            model.addAttribute("hiddenCommitment", member.memberData[Roster.COMMITMENT]);
            model.addAttribute("hiddenInstructor", member.memberData[Roster.INSTRUCTOR]);
            model.addAttribute("hiddenDirector", member.memberData[Roster.DIRECTOR]);
            model.addAttribute("hiddenTeamLead", member.memberData[Roster.TEAM_LEAD]);
            model.addAttribute("hiddenMentoring", member.memberData[Roster.MENTORING]);
            model.addAttribute("hiddenComments", member.memberData[Roster.COMMENTS]);

            addCalendarSyncPanel(model, request, resort, loggedInUserId, patrollerId, patrolData, LOG);

            // 13. Add resort metadata for header
            ResortData resortData = PatrolData.getResortInfo(resort);
            if (resortData != null) {
                model.addAttribute("resortUrl", resortData.getResortURL());
                model.addAttribute("resortImage", resortData.getResortImage());
                model.addAttribute("resortImgHeight", resortData.getImageHeight());
            }

            return "update-info";

        } finally {
            patrolData.close();
        }
    }

    @PostMapping("/UpdateInfo")
    public String updateProfile(@ModelAttribute("memberForm") @Valid MemberUpdateForm memberForm,
                                BindingResult bindingResult,
                                HttpServletRequest request,
                                HttpServletResponse response,
                                Model model) throws IOException {
        // 1. Read resort and ID parameters
        String resort = request.getParameter("resort");
        String patrollerId = request.getParameter("ID");

        // 2. Use ServletAdapter for legacy code compatibility
        javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
        javax.servlet.http.HttpServletResponse javaxResponse = ServletAdapter.toJavaxResponse(response);
        Logger LOG = new Logger(UpdateInfoController.class, javaxRequest, "POST", resort, Logger.INFO);

        // 3. Check for FinalDelete purpose (from delete confirmation page)
        String purpose = request.getParameter("Purpose");
        if ("FinalDelete".equals(purpose)) {
            return handleFinalDelete(resort, patrollerId, request, response, model);
        }

        // Posted back by the form when a director reached this page from the Directors menu;
        // decides where the save returns to, and has to survive a redisplay after an error.
        boolean isEditPatroller = "Edit_Patroller".equals(purpose);

        // 4. Check if this is a director action from Directors menu
        String editInfo = request.getParameter("EditInfo");
        String nameToEdit = request.getParameter("NameToEdit");
        String setNewID = request.getParameter("setNewID");
        String removeName = request.getParameter("removeName");

        if (editInfo != null && nameToEdit != null) {
            // Director clicked "Edit Patroller Info" - redirect to GET with selected patroller
            // nameToEdit is in format "Last, First" - need to find the patroller ID
            SessionData sessionData = new SessionData(javaxRequest, null, LOG);
            PatrolData patrolData = new PatrolData(resort, sessionData, LOG);
            try {
                // Find the patroller by name
                String targetPatrollerId = findPatrollerIdByName(nameToEdit, patrolData);
                if (targetPatrollerId != null) {
                    response.sendRedirect("UpdateInfo?resort=" + resort + "&ID=" + patrollerId +
                                        "&Purpose=Edit_Patroller&EditID=" + targetPatrollerId);
                } else {
                    response.sendRedirect("Directors?resort=" + resort + "&ID=" + patrollerId);
                }
            } finally {
                patrolData.close();
            }
            return null;
        }

        if (removeName != null && nameToEdit != null) {
            // Director clicked "Delete Patroller" - show confirmation page
            return showDeleteConfirmation(resort, patrollerId, nameToEdit, request, response, model);
        }

        if (setNewID != null && nameToEdit != null) {
            // Director clicked "Change ID Number" - redirect to UpdateInfo with selected patroller
            SessionData sessionData = new SessionData(javaxRequest, null, LOG);
            PatrolData patrolData = new PatrolData(resort, sessionData, LOG);
            try {
                // Find the patroller by name
                String targetPatrollerId = findPatrollerIdByName(nameToEdit, patrolData);
                if (targetPatrollerId != null) {
                    response.sendRedirect("UpdateInfo?resort=" + resort + "&ID=" + patrollerId +
                                        "&Purpose=setNewID&EditID=" + targetPatrollerId);
                } else {
                    response.sendRedirect("Directors?resort=" + resort + "&ID=" + patrollerId);
                }
            } finally {
                patrolData.close();
            }
            return null;
        }

        // 4. Validate resort
        if (!PatrolData.isValidResort(resort)) {
            response.sendError(400, "Resort not found: " + resort);
            return null;
        }

        // 5. Initialize session and patrol data
        SessionData sessionData = new SessionData(javaxRequest, null, LOG);
        PatrolData patrolData = new PatrolData(resort, sessionData, LOG);

        try {
            // 6. Validate credentials
            ValidateCredentialsRedirectIfNeeded credentials =
                new ValidateCredentialsRedirectIfNeeded(
                    sessionData, javaxRequest, javaxResponse,
                    "UpdateInfo", patrolData, LOG);

            if (credentials.hasInvalidCredentials()) {
                return null; // Redirect already sent
            }

            // 7. Get logged-in user info
            String loggedInUserId = sessionData.getLoggedInUserId();

            // The ID parameter from the form indicates which member to update
            // This could be the logged-in user updating themselves, or a director editing another member
            // patrollerId already has the value from request.getParameter("ID") on line 433

            // Determine if logged-in user is a director
            Roster loggedInMember = patrolData.getMemberByID(loggedInUserId);
            boolean isDirector = loggedInMember != null && loggedInMember.isDirector();

            // 8. Check for backdoor user (cannot update their own non-existent record).
            // As on the GET, a save aimed at somebody else's record is a real request and falls
            // through; only a save of the backdoor id itself has nothing to write to.
            boolean isBackdoorUser = loggedInUserId.equalsIgnoreCase(sessionData.getBackDoorUser());

            // Add Patroller and Change ID Number post the logged-in id as ID too, but act on another
            // record (the new idNumber / removeOldID), so they must get past this. They did not, and
            // a backdoor "Create New Patroller" was silently bounced back to the form with nothing
            // written and nothing logged - which is how AltaSierra's first director went missing.
            boolean actsOnAnotherRecord = "Add_Patroller".equals(purpose) || "setNewID".equals(purpose);
            if (isBackdoorUser && loggedInUserId.equalsIgnoreCase(patrollerId) && !actsOnAnotherRecord) {
                // Redirect back to GET for backdoor user
                response.sendRedirect("UpdateInfo?resort=" + resort + "&ID=" + patrollerId);
                return null;
            }

            // 7b. The record this POST acts on is whatever ID the form submitted, so confirm the
            //     logged-in member is allowed to touch it before going any further.  The form carries a
            //     password field, so without this check any member could set any other member's password
            //     and take over their account.  Checked ahead of validation because the validation-error
            //     path re-renders the target member's record back into the form.
            if (!isDirector && patrollerId != null && !patrollerId.equals(loggedInUserId)) {
                LOG.error("DENIED update of member " + patrollerId + " by non-director " + loggedInUserId);
                response.sendError(403, "You may only edit your own record");
                return null;
            }

            // 8. Check for validation errors
            if (bindingResult.hasErrors()) {
                // Load member data to re-populate page
                Roster member = patrolData.getMemberByID(patrollerId);
                if (member == null) {
                    model.addAttribute("resort", resort);
                    model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
                    model.addAttribute("patrollerId", patrollerId);
                    model.addAttribute("errorMessage", "Member not found: " + patrollerId);
                    //without this the heading renders "Personal Information for: null"
                    model.addAttribute("memberName", patrollerId);
                    // update-info.html is bound with th:object="${memberForm}"; without one
                    // #fields.hasAnyErrors() throws "Neither BindingResult nor plain target
                    // object for bean name 'memberForm'" and the page 500s instead of
                    // showing this message.
                    model.addAttribute("memberForm", new MemberUpdateForm());
                    model.addAttribute("isBackdoorUser", false);
                model.addAttribute("isAddPatroller", false);

                    // Add resort metadata for header
                    ResortData resortData = PatrolData.getResortInfo(resort);
                    if (resortData != null) {
                        model.addAttribute("resortUrl", resortData.getResortURL());
                        model.addAttribute("resortImage", resortData.getResortImage());
                        model.addAttribute("resortImgHeight", resortData.getImageHeight());
                    }

                    return "update-info";
                }

                // Re-populate all model attributes for error display
                model.addAttribute("resort", resort);
                model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
                model.addAttribute("patrollerId", loggedInUserId);
                model.addAttribute("editingPatrollerId", patrollerId);
                model.addAttribute("memberName", member.getFullName());
                model.addAttribute("isBackdoorUser", false);
                model.addAttribute("isAddPatroller", false);
                model.addAttribute("isSetNewID", false);
                model.addAttribute("isEditPatroller", isEditPatroller);
                model.addAttribute("oldMemberID", null);
                model.addAttribute("isDirector", isDirector);

                // Add read-only display attributes
                model.addAttribute("idNumber", member.memberData[Roster.ID_NUM]);
                model.addAttribute("classification", getClassificationLabel(member));
                model.addAttribute("commitment", getCommitmentLabel(member.memberData[Roster.COMMITMENT]));
                model.addAttribute("instructor", getInstructorLabel(member.memberData[Roster.INSTRUCTOR]));
                model.addAttribute("lastUpdated", member.memberData[Roster.LAST_UPDATED]);

                // Add hidden field values
                model.addAttribute("hiddenClassification", member.memberData[Roster.CLASSIFICATION]);
                model.addAttribute("hiddenCommitment", member.memberData[Roster.COMMITMENT]);
                model.addAttribute("hiddenInstructor", member.memberData[Roster.INSTRUCTOR]);
                model.addAttribute("hiddenDirector", member.memberData[Roster.DIRECTOR]);
                model.addAttribute("hiddenTeamLead", member.memberData[Roster.TEAM_LEAD]);
                model.addAttribute("hiddenMentoring", member.memberData[Roster.MENTORING]);
                model.addAttribute("hiddenComments", member.memberData[Roster.COMMENTS]);

                // Add resort metadata for header
                ResortData resortData = PatrolData.getResortInfo(resort);
                if (resortData != null) {
                    model.addAttribute("resortUrl", resortData.getResortURL());
                    model.addAttribute("resortImage", resortData.getResortImage());
                    model.addAttribute("resortImgHeight", resortData.getImageHeight());
                }

                return "update-info"; // Re-display form with validation errors
            }

            // 9. Check for setNewID purpose (Change ID Number)
            String postPurpose = request.getParameter("Purpose");
            String removeOldID = request.getParameter("removeOldID");
            if ("setNewID".equals(postPurpose) && removeOldID != null) {
                if (rejectIfNotDirector(response, patrolData, loggedInUserId, "setNewID " + removeOldID, LOG)) {
                    return null;
                }
                return handleSetNewID(resort, loggedInUserId, removeOldID, memberForm, request, response, model, sessionData, patrolData, LOG);
            }

            // 9b. Check for Add_Patroller purpose (Adding new member)
            if ("Add_Patroller".equals(postPurpose)) {
                if (rejectIfNotDirector(response, patrolData, loggedInUserId, "Add_Patroller", LOG)) {
                    return null;
                }
                return handleAddPatroller(resort, loggedInUserId, memberForm, bindingResult, request, response, model, sessionData, patrolData, LOG);
            }

            // 10. Load existing member record
            Roster member = patrolData.getMemberByID(patrollerId);
            if (member == null) {
                model.addAttribute("resort", resort);
                model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
                model.addAttribute("patrollerId", patrollerId);
                model.addAttribute("errorMessage", "Member not found: " + patrollerId);
                //without this the heading renders "Personal Information for: null"
                model.addAttribute("memberName", patrollerId);
                // update-info.html is bound with th:object="${memberForm}"; without one
                // #fields.hasAnyErrors() throws "Neither BindingResult nor plain target
                // object for bean name 'memberForm'" and the page 500s instead of
                // showing this message.
                model.addAttribute("memberForm", new MemberUpdateForm());
                model.addAttribute("isBackdoorUser", false);
                model.addAttribute("isAddPatroller", false);
                model.addAttribute("memberForm", memberForm);

                // Add resort metadata for header
                ResortData resortData = PatrolData.getResortInfo(resort);
                if (resortData != null) {
                    model.addAttribute("resortUrl", resortData.getResortURL());
                    model.addAttribute("resortImage", resortData.getResortImage());
                    model.addAttribute("resortImgHeight", resortData.getImageHeight());
                }

                return "update-info";
            }

            // 10. Apply form values to roster
            memberForm.applyToRoster(member, sessionData, LOG, isDirector);

            // 11. Update database
            try {
                Connection connection = patrolData.getConnection(resort, sessionData, LOG);
                String sql = member.getUpdateSQLString(resort, sessionData);
                SqlWriter.executeUpdate(LOG, connection, "updateMember", sql);
                connection.close();
                LOG.info("Successfully updated member: " + patrollerId);
            } catch (Exception e) {
                LOG.logException("Failed to update member: " + patrollerId, e);

                // Re-populate form on error
                model.addAttribute("resort", resort);
                model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
                model.addAttribute("patrollerId", loggedInUserId);
                model.addAttribute("editingPatrollerId", patrollerId);
                model.addAttribute("memberName", member.getFullName());
                model.addAttribute("isBackdoorUser", false);
                model.addAttribute("isAddPatroller", false);
                model.addAttribute("isSetNewID", false);
                model.addAttribute("isEditPatroller", isEditPatroller);
                model.addAttribute("oldMemberID", null);
                model.addAttribute("isDirector", isDirector);
                model.addAttribute("memberForm", memberForm);
                model.addAttribute("errorMessage", "Database error: Failed to update profile. Please try again.");

                // Add read-only display attributes
                model.addAttribute("idNumber", member.memberData[Roster.ID_NUM]);
                model.addAttribute("classification", getClassificationLabel(member));
                model.addAttribute("commitment", getCommitmentLabel(member.memberData[Roster.COMMITMENT]));
                model.addAttribute("instructor", getInstructorLabel(member.memberData[Roster.INSTRUCTOR]));
                model.addAttribute("lastUpdated", member.memberData[Roster.LAST_UPDATED]);

                // Add hidden field values
                model.addAttribute("hiddenClassification", member.memberData[Roster.CLASSIFICATION]);
                model.addAttribute("hiddenCommitment", member.memberData[Roster.COMMITMENT]);
                model.addAttribute("hiddenInstructor", member.memberData[Roster.INSTRUCTOR]);
                model.addAttribute("hiddenDirector", member.memberData[Roster.DIRECTOR]);
                model.addAttribute("hiddenTeamLead", member.memberData[Roster.TEAM_LEAD]);
                model.addAttribute("hiddenMentoring", member.memberData[Roster.MENTORING]);
                model.addAttribute("hiddenComments", member.memberData[Roster.COMMENTS]);

                // Add resort metadata for header
                ResortData resortData = PatrolData.getResortInfo(resort);
                if (resortData != null) {
                    model.addAttribute("resortUrl", resortData.getResortURL());
                    model.addAttribute("resortImage", resortData.getResortImage());
                    model.addAttribute("resortImgHeight", resortData.getImageHeight());
                }

                return "update-info";
            }

            // 12. Saved. Return the user to wherever they started rather than redisplaying the
            // form - a redirect also means a browser refresh will not repost the update.
            // A director who came in from the Directors page goes back there; anyone who
            // clicked "My Info" goes back to the calendar.
            if (isEditPatroller) {
                return "redirect:/Directors?resort=" + resort + "&ID=" + loggedInUserId;
            }
            return "redirect:/MonthCalendar?resort=" + resort + "&ID=" + loggedInUserId;

        } finally {
            patrolData.close();
        }
    }


    /**
     * Find patroller ID by their name in "Last, First" format.
     * Iterates through the roster to find a matching member.
     */
    private String findPatrollerIdByName(String nameToEdit, PatrolData patrolData) {
        if (nameToEdit == null || nameToEdit.trim().isEmpty()) {
            return null;
        }

        ResultSet rosterResults = patrolData.resetRoster();
        Roster member;
        while ((member = patrolData.nextMember("", rosterResults)) != null) {
            String memberName = member.getLast() + ", " + member.getFirst();
            if (memberName.equals(nameToEdit)) {
                return member.getID();
            }
        }
        return null;
    }

    /**
     * Show empty form for adding a new patroller.
     */
    private String showAddPatrollerForm(
            String resort,
            String loggedInUserId,
            PatrolData patrolData,
            Model model,
            Logger LOG) {

        // Create empty form with sensible defaults for patrol fields
        MemberUpdateForm memberForm = new MemberUpdateForm();
        memberForm.setClassification("CAN"); // Candidate
        memberForm.setCommitment("2");       // Full Time - what a patroller being added almost always is
        memberForm.setDirector("");          // No
        memberForm.setTeamLead("0");         // No
        memberForm.setMentoring("0");        // No
        memberForm.setEmergencyCallUp("N");  // No
        memberForm.setSubstituteList("N");   // No
        memberForm.setComments("");

        // Add model attributes
        model.addAttribute("resort", resort);
        model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
        model.addAttribute("patrollerId", loggedInUserId);
        model.addAttribute("editingPatrollerId", "");
        model.addAttribute("memberName", "New Patroller");
        model.addAttribute("isBackdoorUser", false);
        model.addAttribute("isDirector", false);
        model.addAttribute("isAddPatroller", true);
        model.addAttribute("isSetNewID", false);
        model.addAttribute("memberForm", memberForm);

        // Display attributes (not shown in add-patroller mode but needed to avoid null)
        model.addAttribute("idNumber", "");
        model.addAttribute("classification", "");
        model.addAttribute("commitment", "");
        model.addAttribute("instructor", "");
        model.addAttribute("lastUpdated", "");

        // Add resort metadata for header
        ResortData resortData = PatrolData.getResortInfo(resort);
        if (resortData != null) {
            model.addAttribute("resortUrl", resortData.getResortURL());
            model.addAttribute("resortImage", resortData.getResortImage());
            model.addAttribute("resortImgHeight", resortData.getImageHeight());
        }

        return "update-info";
    }

    /**
     * Show delete confirmation page.
     */
    private String showDeleteConfirmation(
            String resort,
            String patrollerId,
            String nameToEdit,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model) throws IOException {

        javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
        javax.servlet.http.HttpServletResponse javaxResponse = ServletAdapter.toJavaxResponse(response);
        Logger LOG = new Logger(UpdateInfoController.class, javaxRequest, "POST", resort, Logger.INFO);

        if (!PatrolData.isValidResort(resort)) {
            response.sendError(400, "Resort not found: " + resort);
            return null;
        }

        SessionData sessionData = new SessionData(javaxRequest, null, LOG);
        PatrolData patrolData = new PatrolData(resort, sessionData, LOG);

        ValidateCredentialsRedirectIfNeeded credentials =
            new ValidateCredentialsRedirectIfNeeded(
                sessionData, javaxRequest, javaxResponse,
                "UpdateInfo", patrolData, LOG);

        if (credentials.hasInvalidCredentials()) {
            patrolData.close();
            return null;
        }

        try {
            // The confirmation page shows another member's record, and posts back to FinalDelete
            if (rejectIfNotDirector(response, patrolData, sessionData.getLoggedInUserId(), "delete confirmation", LOG)) {
                return null;
            }

            // Find the member to delete
            Roster member = patrolData.getMemberByLastNameFirstName(nameToEdit);
            if (member == null) {
                LOG.error("Member not found: " + nameToEdit);
                response.sendRedirect("Directors?resort=" + resort + "&ID=" + patrollerId);
                return null;
            }

            // Add model attributes for confirmation page
            model.addAttribute("resort", resort);
            model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
            model.addAttribute("patrollerId", patrollerId);
            model.addAttribute("nameToEdit", nameToEdit);
            model.addAttribute("memberName", member.getFullName());
            model.addAttribute("memberData", member);

            // Add resort metadata for header
            ResortData resortData = PatrolData.getResortInfo(resort);
            if (resortData != null) {
                model.addAttribute("resortUrl", resortData.getResortURL());
                model.addAttribute("resortImage", resortData.getResortImage());
                model.addAttribute("resortImgHeight", resortData.getImageHeight());
            }

            return "delete-patroller-confirm";

        } finally {
            patrolData.close();
        }
    }

    /**
     * Handle final deletion of patroller record.
     */
    private String handleFinalDelete(
            String resort,
            String patrollerId,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model) throws IOException {

        javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
        javax.servlet.http.HttpServletResponse javaxResponse = ServletAdapter.toJavaxResponse(response);
        Logger LOG = new Logger(UpdateInfoController.class, javaxRequest, "POST", resort, Logger.INFO);

        if (!PatrolData.isValidResort(resort)) {
            response.sendError(400, "Resort not found: " + resort);
            return null;
        }

        SessionData sessionData = new SessionData(javaxRequest, null, LOG);
        PatrolData patrolData = new PatrolData(resort, sessionData, LOG);

        ValidateCredentialsRedirectIfNeeded credentials =
            new ValidateCredentialsRedirectIfNeeded(
                sessionData, javaxRequest, javaxResponse,
                "UpdateInfo", patrolData, LOG);

        if (credentials.hasInvalidCredentials()) {
            patrolData.close();
            return null;
        }

        try {
            // Deleting a member removes their roster row and rewrites every assignment that
            // referenced them, so this is directors only.
            if (rejectIfNotDirector(response, patrolData, sessionData.getLoggedInUserId(), "FinalDelete", LOG)) {
                return null;
            }

            String nameToEdit = request.getParameter("NameToEdit");
            if (nameToEdit == null) {
                LOG.error("NameToEdit parameter missing for FinalDelete");
                response.sendRedirect("Directors?resort=" + resort + "&ID=" + patrollerId);
                return null;
            }

            // Find the member to delete
            Roster member = patrolData.getMemberByLastNameFirstName(nameToEdit);
            if (member == null) {
                LOG.error("Member not found for deletion: " + nameToEdit);
                response.sendRedirect("Directors?resort=" + resort + "&ID=" + patrollerId);
                return null;
            }

            String memberIdToDelete = member.getID();
            String memberName = member.getFullName();

            // Delete from database
            Connection connection = patrolData.getConnection(resort, sessionData, LOG);
            String sql = member.getDeleteSQLString(resort);
            SqlWriter.executeUpdate(LOG, connection, "deleteMember", sql);

            // Replace member ID with "0" in assignments table
            updateAssignmentsAfterDelete(memberIdToDelete, connection, LOG);

            LOG.info("Successfully deleted member: " + memberName + " (ID: " + memberIdToDelete + ")");

            // Show success page
            model.addAttribute("resort", resort);
            model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
            model.addAttribute("patrollerId", patrollerId);
            model.addAttribute("memberName", memberName);
            model.addAttribute("deleteSuccess", true);

            // Add resort metadata for header
            ResortData resortData = PatrolData.getResortInfo(resort);
            if (resortData != null) {
                model.addAttribute("resortUrl", resortData.getResortURL());
                model.addAttribute("resortImage", resortData.getResortImage());
                model.addAttribute("resortImgHeight", resortData.getImageHeight());
            }

            return "delete-patroller-success";

        } catch (Exception e) {
            LOG.logException("Failed to delete member", e);
            response.sendRedirect("Directors?resort=" + resort + "&ID=" + patrollerId + "&error=delete_failed");
            return null;
        } finally {
            patrolData.close();
        }
    }

    /**
     * Update assignments table after deleting a patroller.
     * Replace the deleted member's ID with "0" in all assignments.
     */
    private void updateAssignmentsAfterDelete(String deletedId, Connection connection, Logger LOG) throws Exception {
        // Update all assignment patroller fields (P0 through P9)
        for (int i = 0; i < 10; i++) {
            String sql = "UPDATE assignments SET P" + i + " = '0' WHERE P" + i + " = ?";
            SqlWriter.executeUpdate(LOG, connection, "clearDeletedMemberFromAssignments",
                                    sql, statement -> statement.setString(1, deletedId));
        }
    }

    /**
     * Handle setting a new ID for a patroller.
     */
    private String handleSetNewID(
            String resort,
            String loggedInUserId,
            String oldMemberID,
            MemberUpdateForm memberForm,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model,
            SessionData sessionData,
            PatrolData patrolData,
            Logger LOG) throws IOException {

        String newMemberID = memberForm.getIdNumber();

        // Check if new ID is already in use
        Roster existingMember = patrolData.getMemberByID(newMemberID);
        if (existingMember != null && !newMemberID.equals(oldMemberID)) {
            // ID already in use - show error
            Roster oldMember = patrolData.getMemberByID(oldMemberID);
            model.addAttribute("resort", resort);
            model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
            model.addAttribute("patrollerId", loggedInUserId);
            model.addAttribute("editingPatrollerId", oldMemberID);
            model.addAttribute("memberName", oldMember != null ? oldMember.getFullName() : "Unknown");
            model.addAttribute("isBackdoorUser", false);
                model.addAttribute("isAddPatroller", false);
            model.addAttribute("memberForm", memberForm);
            model.addAttribute("isSetNewID", true);
            model.addAttribute("isDirector", true);   //past rejectIfNotDirector to reach here
            model.addAttribute("oldMemberID", oldMemberID);
            model.addAttribute("errorMessage", "ERROR: ID '" + newMemberID + "' is already owned by " + existingMember.getFullName());

            // Add read-only attributes
            if (oldMember != null) {
                model.addAttribute("idNumber", oldMember.memberData[Roster.ID_NUM]);
                model.addAttribute("classification", getClassificationLabel(oldMember));
                model.addAttribute("commitment", getCommitmentLabel(oldMember.memberData[Roster.COMMITMENT]));
                model.addAttribute("instructor", getInstructorLabel(oldMember.memberData[Roster.INSTRUCTOR]));
                model.addAttribute("lastUpdated", oldMember.memberData[Roster.LAST_UPDATED]);

                model.addAttribute("hiddenClassification", oldMember.memberData[Roster.CLASSIFICATION]);
                model.addAttribute("hiddenCommitment", oldMember.memberData[Roster.COMMITMENT]);
                model.addAttribute("hiddenInstructor", oldMember.memberData[Roster.INSTRUCTOR]);
                model.addAttribute("hiddenDirector", oldMember.memberData[Roster.DIRECTOR]);
                model.addAttribute("hiddenTeamLead", oldMember.memberData[Roster.TEAM_LEAD]);
                model.addAttribute("hiddenMentoring", oldMember.memberData[Roster.MENTORING]);
                model.addAttribute("hiddenComments", oldMember.memberData[Roster.COMMENTS]);
            }

            // Add resort metadata
            ResortData resortData = PatrolData.getResortInfo(resort);
            if (resortData != null) {
                model.addAttribute("resortUrl", resortData.getResortURL());
                model.addAttribute("resortImage", resortData.getResortImage());
                model.addAttribute("resortImgHeight", resortData.getImageHeight());
            }

            return "update-info";
        }

        try {
            // Load old member data
            Roster oldMember = patrolData.getMemberByID(oldMemberID);
            if (oldMember == null) {
                LOG.error("Old member not found: " + oldMemberID);
                response.sendRedirect("Directors?resort=" + resort + "&ID=" + loggedInUserId);
                return null;
            }

            // Apply form values to create new roster entry
            memberForm.applyToRoster(oldMember, sessionData, LOG);

            Connection connection = patrolData.getConnection(resort, sessionData, LOG);

            if (newMemberID.equals(oldMemberID)) {
                // ID unchanged - just update the record
                String sql = oldMember.getUpdateSQLString(resort, sessionData);
                SqlWriter.executeUpdate(LOG, connection, "updateMember", sql);
                LOG.info("Updated member without ID change: " + oldMemberID);
            } else {
                // ID changed - update assignments, insert new, delete old
                updateAssignmentsForIDChange(oldMemberID, newMemberID, connection, LOG);

                String insertSql = oldMember.getInsertSQLString(resort, sessionData);
                SqlWriter.executeUpdate(LOG, connection, "insertMemberWithNewId", insertSql);

                String deleteSql = "DELETE FROM roster WHERE IDNumber = ?";
                SqlWriter.executeUpdate(LOG, connection, "deleteMemberOldId", deleteSql,
                                        statement -> statement.setString(1, oldMemberID));

                LOG.info("Changed member ID from " + oldMemberID + " to " + newMemberID + ".  Done by " + loggedInUserId);
            }

            // Redirect to Directors with success
            response.sendRedirect("Directors?resort=" + resort + "&ID=" + loggedInUserId);
            return null;

        } catch (Exception e) {
            LOG.logException("Failed to change member ID", e);
            response.sendRedirect("Directors?resort=" + resort + "&ID=" + loggedInUserId + "&error=id_change_failed");
            return null;
        }
    }

    /**
     * Update assignments table when changing a patroller's ID.
     * Replace old ID with new ID in all assignment slots.
     */
    private void updateAssignmentsForIDChange(String oldId, String newId, Connection connection, Logger LOG)
            throws Exception {
        // Update all assignment patroller fields (P0 through P9)
        for (int i = 0; i < 10; i++) {
            String sql = "UPDATE assignments SET P" + i + " = ? WHERE P" + i + " = ?";
            SqlWriter.executeUpdate(LOG, connection, "remapMemberIdInAssignments", sql, statement -> {
                statement.setString(1, newId);
                statement.setString(2, oldId);
            });
        }
    }

    /**
     * Handle adding a new patroller.
     */
    private String handleAddPatroller(
            String resort,
            String loggedInUserId,
            MemberUpdateForm memberForm,
            BindingResult bindingResult,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model,
            SessionData sessionData,
            PatrolData patrolData,
            Logger LOG) throws IOException {

        // Get the new ID number from the form
        String newIdNumber = memberForm.getIdNumber();
        if (newIdNumber == null || newIdNumber.trim().isEmpty()) {
            model.addAttribute("resort", resort);
            model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
            model.addAttribute("patrollerId", loggedInUserId);
            model.addAttribute("isSetNewID", false);
            model.addAttribute("isAddPatroller", true);
            //without these the heading renders "Personal Information for: null",
            //and the director-only fields fall back to read-only text
            model.addAttribute("memberName", "New Patroller");
            model.addAttribute("isDirector", true);
            model.addAttribute("errorMessage", "ID Number is required for new patroller");
            model.addAttribute("memberForm", memberForm);
            return "update-info";
        }

        // Validate phone number format for new patrollers; blank is fine, non-blank must be 999-999-9999
        boolean homePhoneValid = isValidPhoneFormat(memberForm.getHomePhone());
        boolean workPhoneValid = isValidPhoneFormat(memberForm.getWorkPhone());
        boolean cellPhoneValid = isValidPhoneFormat(memberForm.getCellPhone());
        if (!homePhoneValid || !workPhoneValid || !cellPhoneValid) {
            String phoneFormatError = "Format must be 999-999-9999, or left blank";
            if (!homePhoneValid) {
                bindingResult.rejectValue("homePhone", "pattern.homePhone", phoneFormatError);
            }
            if (!workPhoneValid) {
                bindingResult.rejectValue("workPhone", "pattern.workPhone", phoneFormatError);
            }
            if (!cellPhoneValid) {
                bindingResult.rejectValue("cellPhone", "pattern.cellPhone", phoneFormatError);
            }
            model.addAttribute("resort", resort);
            model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
            model.addAttribute("patrollerId", loggedInUserId);
            model.addAttribute("isSetNewID", false);
            model.addAttribute("isAddPatroller", true);
            //without these the heading renders "Personal Information for: null",
            //and the director-only fields fall back to read-only text
            model.addAttribute("memberName", "New Patroller");
            model.addAttribute("isDirector", true);
            model.addAttribute("memberForm", memberForm);
            return "update-info";
        }

        // Check if ID already exists
        Roster existingMember = patrolData.getMemberByID(newIdNumber);
        if (existingMember != null) {
            model.addAttribute("resort", resort);
            model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
            model.addAttribute("patrollerId", loggedInUserId);
            model.addAttribute("isSetNewID", false);
            model.addAttribute("isAddPatroller", true);
            //without these the heading renders "Personal Information for: null",
            //and the director-only fields fall back to read-only text
            model.addAttribute("memberName", "New Patroller");
            model.addAttribute("isDirector", true);
            model.addAttribute("errorMessage", "ID Number " + newIdNumber + " already exists");
            model.addAttribute("memberForm", memberForm);
            return "update-info";
        }

        // Create new roster entry
        Roster newMember = new Roster(LOG);
        newMember.memberData[Roster.ID_NUM] = newIdNumber;

        // Apply form values including director-editable patrol fields
        memberForm.applyToRoster(newMember, sessionData, LOG, true);

        newMember.memberData[Roster.LAST_UPDATED] = new java.util.Date().toString();

        // Write new member to database
        try {
            Connection connection = patrolData.getConnection(resort, sessionData, LOG);
            String sql = newMember.getInsertSQLString(resort, sessionData);
            SqlWriter.executeUpdate(LOG, connection, "addMember", sql);
            connection.close();
            LOG.info("Successfully added new member: " + newIdNumber);
        } catch (Exception e) {
            LOG.logException("Failed to add new member: " + newIdNumber, e);
            model.addAttribute("resort", resort);
            model.addAttribute("resortFullName", PatrolData.getResortFullName(resort, LOG));
            model.addAttribute("patrollerId", loggedInUserId);
            model.addAttribute("isSetNewID", false);
            model.addAttribute("isAddPatroller", true);
            //without these the heading renders "Personal Information for: null",
            //and the director-only fields fall back to read-only text
            model.addAttribute("memberName", "New Patroller");
            model.addAttribute("isDirector", true);
            model.addAttribute("errorMessage", "Database error: Failed to add new patroller. Please try again.");
            model.addAttribute("memberForm", memberForm);
            return "update-info";
        }

        // Redirect to Directors page
        response.sendRedirect("Directors?resort=" + resort + "&ID=" + loggedInUserId);
        return null;
    }

    /**
     * The "Automatically sync my PatrolCalendar shifts" panel, when this viewer should see one.
     *
     * <p>Three conditions, all of which have to hold: the resort is cleared for calendar sync, its
     * director has switched it on, and <b>the member is looking at their own record</b>. That last
     * one matters - a director editing somebody else's My Info must not be shown, still less able
     * to create, a link that reads that person's schedule.
     *
     * <p>Never throws. This is a panel on a page every member uses to change their phone number;
     * a resort whose token table is missing gets no panel rather than no My Info.
     */
    private void addCalendarSyncPanel(Model model, HttpServletRequest request, String resort,
                                      String loggedInUserId, String viewingPatrollerId,
                                      PatrolData patrolData, Logger LOG) {
        model.addAttribute("showCalendarSync", false);
        model.addAttribute("calendarSyncUnavailable", null);
        try {
            //Somebody else's My Info. A calendar link is personal, so there is nothing here for a
            //director looking at another member - not even a notice saying so, which would only be
            //a sentence about a feature that is not theirs to use from this page.
            if (loggedInUserId == null || !loggedInUserId.equals(viewingPatrollerId)) {
                return;
            }

            //The two ways it can be unavailable are told apart on purpose: one of them the member
            //can do something about. Saying nothing at all - which is what this page used to do -
            //leaves somebody who has heard about the feature with no idea why they cannot see it.
            if (!PatrolData.maySwitchOnCalendarSync(resort)) {
                model.addAttribute("calendarSyncUnavailable",
                                   "This is a demonstration resort, so its patrollers are made up "
                                     + "and their shifts are never sent anywhere - not to a "
                                     + "personal calendar and not by email. Everything else on "
                                     + "this page works normally.");
                return;
            }

            DirectorSettings settings = patrolData.readDirectorSettings();
            if (settings == null || !settings.getSyncEnabled()) {
                model.addAttribute("calendarSyncUnavailable",
                                   "Your patrol has not switched this on yet. A director can turn "
                                     + "it on under Web Site Preferences, and it will appear here "
                                     + "for everybody once they do.");
                return;
            }
            model.addAttribute("showCalendarSync", true);

            String token =
                CalendarFeedToken.forPatroller(LOG, patrolData.getConnection(), loggedInUserId);
            model.addAttribute("calendarFeedUrl",
                               token == null ? null : feedUrl(request, resort, token));
        }
        catch (Exception e) {
            LOG.logException("could not build the calendar sync panel", e);
            model.addAttribute("showCalendarSync", false);
            model.addAttribute("calendarSyncUnavailable", null);
        }
    }

    /**
     * The absolute URL a calendar app will fetch.
     *
     * <p>Built from the request rather than from a constant, so the link a patroller copies is on
     * the domain they are actually using - the site answers on two, and handing somebody the other
     * one works but looks wrong. nginx passes the original Host through
     * ({@code server.forward-headers-strategy=native}), so this is the name in their address bar.
     */
    private String feedUrl(HttpServletRequest request, String resort, String token) {
        StringBuilder url = new StringBuilder(request.getScheme()).append("://")
                                                                  .append(request.getServerName());
        int port = request.getServerPort();
        boolean standard = ("http".equals(request.getScheme()) && port == 80)
                             || ("https".equals(request.getScheme()) && port == 443);
        if (!standard && port > 0) {
            url.append(':').append(port);
        }
        return url.append(request.getContextPath())
                  .append(CalendarFeedController.FEED_PREFIX)
                  .append(resort).append('/').append(token).append(".ics").toString();
    }

    /**
     * Create this member's subscription link, or replace the one they have.
     *
     * <p>One action for both, because "reset" and "create" differ only in whether a row was already
     * there - and a reset path that is only exercised after something has gone wrong is the one
     * that turns out not to work.
     *
     * <p>Acts on the <b>session's</b> member, never on a posted id: this hands out a key to
     * somebody's schedule, and the id in a form is whatever the sender typed.
     */
    @PostMapping("/UpdateInfo/calendarLink")
    public String calendarLink(@RequestParam String resort,
                               @RequestParam(name = "remove", required = false) String remove,
                               HttpServletRequest request,
                               HttpServletResponse response) throws IOException {

        javax.servlet.http.HttpServletRequest javaxRequest = ServletAdapter.toJavaxRequest(request);
        javax.servlet.http.HttpServletResponse javaxResponse = ServletAdapter.toJavaxResponse(response);
        Logger LOG = new Logger(UpdateInfoController.class, javaxRequest, "POST", resort, Logger.INFO);

        if (!PatrolData.isValidResort(resort)) {
            response.sendError(400, "Resort not found: " + resort);
            return null;
        }

        SessionData sessionData = new SessionData(javaxRequest, null, LOG);
        PatrolData patrolData = new PatrolData(resort, sessionData, LOG);

        ValidateCredentialsRedirectIfNeeded credentials =
            new ValidateCredentialsRedirectIfNeeded(sessionData, javaxRequest, javaxResponse,
                                                    "UpdateInfo", patrolData, LOG);
        if (credentials.hasInvalidCredentials()) {
            patrolData.close();
            return null;
        }

        try {
            String loggedInUserId = sessionData.getLoggedInUserId();
            DirectorSettings settings = patrolData.readDirectorSettings();
            if (!PatrolData.maySwitchOnCalendarSync(resort)
                  || settings == null || !settings.getSyncEnabled()) {
                LOG.info("calendar link requested where sync is not on: " + resort);
                response.sendError(404);
                return null;
            }

            if (remove != null && !remove.isEmpty()) {
                CalendarFeedToken.revoke(LOG, patrolData.getConnection(), loggedInUserId);
            }
            else {
                CalendarFeedToken.issue(LOG, patrolData.getConnection(), loggedInUserId);
            }

            response.sendRedirect("../UpdateInfo?resort=" + resort + "&ID=" + loggedInUserId);
            return null;
        }
        finally {
            patrolData.close();
        }
    }
}
