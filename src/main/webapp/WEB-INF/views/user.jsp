<%@ include file="layout.jspf" %>
<div class="page-heading"><div><p class="eyebrow">ADMINISTRATION / USER DETAILS</p><h1 class="wrap-anywhere"><c:out value="${user.username}"/></h1><p class="lead">Account details, brought together.</p></div><a class="button secondary" href="${contextPath}/users">Back to directory</a></div><section class="card"><div class="directory-heading"><h2>Profile information</h2><span class="pill"><c:out value="${Result}"/></span></div><dl class="details-grid">
<dt>Email</dt><dd><c:out value="${user.userEmail}"/></dd>
<dt>Date of birth</dt><dd><c:out value="${user.dateOfBirth}"/></dd>
<dt>Father's name</dt><dd><c:out value="${user.fatherName}"/></dd>
<dt>Mother's name</dt><dd><c:out value="${user.motherName}"/></dd>
<dt>Gender</dt><dd><c:out value="${user.gender}"/></dd>
<dt>Language</dt><dd><c:out value="${user.language}"/></dd>
<dt>Marital status</dt><dd><c:out value="${user.maritalStatus}"/></dd>
<dt>Nationality</dt><dd><c:out value="${user.nationality}"/></dd>
<dt>Permanent address</dt><dd><c:out value="${user.permanentAddress}"/></dd>
<dt>Temporary address</dt><dd><c:out value="${user.tempAddress}"/></dd>
<dt>Phone number</dt><dd><c:out value="${user.phoneNumber}"/></dd>
<dt>Secondary phone number</dt><dd><c:out value="${user.secondaryPhoneNumber}"/></dd>
<dt>Primary occupation</dt><dd><c:out value="${user.primaryOccupation}"/></dd>
<dt>Secondary occupation</dt><dd><c:out value="${user.secondaryOccupation}"/></dd>
<dt>Skills</dt><dd><c:out value="${user.skills}"/></dd>
<dt>Working experience</dt><dd><c:out value="${user.workingExperience}"/></dd>
</dl></section>
<%@ include file="footer.jspf" %>
