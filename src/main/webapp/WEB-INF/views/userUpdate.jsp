<%@ include file="layout.jspf" %>
<div class="page-heading"><div><p class="eyebrow">MY PROFILE</p><h1>A little more about you.</h1><p class="lead">Keep your details together, ready for your next chapter.</p></div><a class="button secondary" href="${contextPath}/welcome">Back to overview</a></div><div class="profile-layout"><aside class="profile-aside"><img src="${contextPath}/resources/art/profile.svg" alt="Illustration of personal details organized on a profile card" width="560" height="420"><h2>Your story, in one place.</h2><p>Review your details, make your changes, then save your profile below.</p><a class="text-link" href="${contextPath}/upload">Upload a profile image &#8594;</a></aside><section class="card profile-form"><form:form modelAttribute="user" method="post"><fieldset><legend>The essentials</legend><p class="subtle">Keep your contact information up to date.</p><div class="grid">
<div class="field"><label for="username">Username</label><form:input id="username" path="username" readonly="true"/></div>
<div class="field"><label for="userEmail">Email</label><form:input id="userEmail" path="userEmail" maxlength="255" type="email" required="required" autocomplete="email"/></div>
<div class="field"><label for="phoneNumber">Phone number</label><form:input id="phoneNumber" path="phoneNumber" maxlength="255"/></div>
<div class="field"><label for="secondaryPhoneNumber">Secondary phone number</label><form:input id="secondaryPhoneNumber" path="secondaryPhoneNumber" maxlength="255"/></div>
</div></fieldset>
<fieldset><legend>A little about you</legend><p class="subtle">Add the details you want to keep with your profile.</p><div class="grid">
<div class="field"><label for="dateOfBirth">Date of birth</label><form:input id="dateOfBirth" path="dateOfBirth" maxlength="255"/></div>
<div class="field"><label for="gender">Gender</label><form:input id="gender" path="gender" maxlength="255"/></div>
<div class="field"><label for="language">Language</label><form:input id="language" path="language" maxlength="255"/></div>
<div class="field"><label for="nationality">Nationality</label><form:input id="nationality" path="nationality" maxlength="255"/></div>
<div class="field"><label for="maritalStatus">Marital status</label><form:input id="maritalStatus" path="maritalStatus" maxlength="255"/></div>
<div class="field"><label for="fatherName">Father's name</label><form:input id="fatherName" path="fatherName" maxlength="255"/></div>
<div class="field"><label for="motherName">Mother's name</label><form:input id="motherName" path="motherName" maxlength="255"/></div>
</div></fieldset>
<fieldset><legend>Where you call home</legend><p class="subtle">Keep your address details together.</p><div class="grid">
<div class="field"><label for="permanentAddress">Permanent address</label><form:input id="permanentAddress" path="permanentAddress" maxlength="255"/></div>
<div class="field"><label for="tempAddress">Temporary address</label><form:input id="tempAddress" path="tempAddress" maxlength="255"/></div>
</div></fieldset>
<fieldset><legend>What you do</legend><p class="subtle">Your experience, interests, and professional skills.</p><div class="grid">
<div class="field"><label for="primaryOccupation">Primary occupation</label><form:input id="primaryOccupation" path="primaryOccupation" maxlength="255"/></div>
<div class="field"><label for="secondaryOccupation">Secondary occupation</label><form:input id="secondaryOccupation" path="secondaryOccupation" maxlength="255"/></div>
<div class="field"><label for="skills">Skills</label><form:input id="skills" path="skills" maxlength="255"/></div>
<div class="field"><label for="workingExperience">Working experience</label><form:input id="workingExperience" path="workingExperience" maxlength="255"/></div>
</div></fieldset>
<div class="form-actions"><p class="subtle">Ready? Save your latest details.</p><button type="submit">Save profile</button></div></form:form></section></div>
<%@ include file="footer.jspf" %>
