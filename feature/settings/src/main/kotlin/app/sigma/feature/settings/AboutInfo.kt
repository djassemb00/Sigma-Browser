package app.sigma.feature.settings

import androidx.annotation.StringRes

/**
 * One third-party component as the About screen states it.
 *
 * The list is deliberately short and literal: every entry is something the APK
 * actually contains, with the license it actually ships under. A component that
 * is not in the build does not appear here, and a license name is never guessed.
 */
data class AboutComponent(
    val name: String,
    val license: String,
    /** Why it is in the build. A resource: the About screen exists in three languages. */
    @StringRes val noteRes: Int,
    /** Full license text when the license requires shipping it with the binary. */
    val licenseText: String? = null,
    /** Where to read it when it is too long to ship, or lives in the repository. */
    val linkUrl: String? = null,
)

/**
 * Everything the About screen shows that is not a string resource: the
 * components, the links, and the version label. Kept free of Android types so
 * the invariants below can be tested on the JVM.
 */
object AboutInfo {

    /** The app's own license: the LICENSE file at the repository root. */
    const val APP_LICENSE = "MPL 2.0"
    const val LICENSE_URL = "https://github.com/djassemb00/Sigma-Browser/blob/main/LICENSE"

    /** Canonical public texts, so every row in the dialog leads somewhere. */
    const val MPL_URL = "https://www.mozilla.org/MPL/2.0/"
    const val APACHE_URL = "https://www.apache.org/licenses/LICENSE-2.0"

    const val SOURCE_URL = "https://github.com/djassemb00/Sigma-Browser"
    const val ISSUES_URL = "https://github.com/djassemb00/Sigma-Browser/issues"
    const val SECURITY_URL = "https://github.com/djassemb00/Sigma-Browser/blob/main/SECURITY.md"

    /** Only these licenses may appear; a typo must fail the build, not the store review. */
    val knownLicenses = setOf(
        "MPL 2.0",
        "Apache 2.0",
        "SIL OFL 1.1",
        "Sigma",
    )

    val components: List<AboutComponent> = listOf(
        AboutComponent(
            name = "Sigma Web",
            license = APP_LICENSE,
            noteRes = R.string.about_component_sigma,
            linkUrl = LICENSE_URL,
        ),
        AboutComponent(
            name = "GeckoView",
            license = "MPL 2.0",
            noteRes = R.string.about_component_gecko,
            linkUrl = MPL_URL,
        ),
        AboutComponent(
            name = "AndroidX · Jetpack Compose",
            license = "Apache 2.0",
            noteRes = R.string.about_component_androidx,
            linkUrl = APACHE_URL,
        ),
        AboutComponent(
            name = "Kotlin · kotlinx.coroutines",
            license = "Apache 2.0",
            noteRes = R.string.about_component_kotlin,
            linkUrl = APACHE_URL,
        ),
        AboutComponent(
            name = "IBM Plex Sans Arabic",
            license = "SIL OFL 1.1",
            noteRes = R.string.about_component_font,
            licenseText = OFL_TEXT,
        ),
        AboutComponent(
            name = "Sigma Blocker (WebExtension)",
            license = "Sigma",
            noteRes = R.string.about_component_blocker,
            linkUrl = LICENSE_URL,
        ),
    )

    /** `0.29.0 (30)`: the version the user can quote in a bug report. */
    fun versionLabel(versionName: String, versionCode: Int): String = "$versionName ($versionCode)"

    fun componentFor(name: String): AboutComponent? = components.firstOrNull { it.name == name }

    // The font is bundled in the APK, and OFL 1.1 requires the license to travel
    // with it; keeping the text here puts it inside the app instead of only in
    // the repository, where a user cannot reach it.
    private const val OFL_TEXT = """Copyright © 2017 IBM Corp. with Reserved Font Name "Plex"

This Font Software is licensed under the SIL Open Font License, Version 1.1.

This license is copied below, and is also available with a FAQ at: http://scripts.sil.org/OFL


-----------------------------------------------------------
SIL OPEN FONT LICENSE Version 1.1 - 26 February 2007
-----------------------------------------------------------

PREAMBLE
The goals of the Open Font License (OFL) are to stimulate worldwide
development of collaborative font projects, to support the font creation
efforts of academic and linguistic communities, and to provide a free and
open framework in which fonts may be shared and improved in partnership
with others.

The OFL allows the licensed fonts to be used, studied, modified and
redistributed freely as long as they are not sold by themselves. The
fonts, including any derivative works, can be bundled, embedded, 
redistributed and/or sold with any software provided that any reserved
names are not used by derivative works. The fonts and derivatives,
however, cannot be released under any other type of license. The
requirement for fonts to remain under this license does not apply
to any document created using the fonts or their derivatives.

DEFINITIONS
"Font Software" refers to the set of files released by the Copyright
Holder(s) under this license and clearly marked as such. This may
include source files, build scripts and documentation.

"Reserved Font Name" refers to any names specified as such after the
copyright statement(s).

"Original Version" refers to the collection of Font Software components as
distributed by the Copyright Holder(s).

"Modified Version" refers to any derivative made by adding to, deleting,
or substituting -- in part or in whole -- any of the components of the
Original Version, by changing formats or by porting the Font Software to a
new environment.

"Author" refers to any designer, engineer, programmer, technical
writer or other person who contributed to the Font Software.

PERMISSION & CONDITIONS
Permission is hereby granted, free of charge, to any person obtaining
a copy of the Font Software, to use, study, copy, merge, embed, modify,
redistribute, and sell modified and unmodified copies of the Font
Software, subject to the following conditions:

1) Neither the Font Software nor any of its individual components,
in Original or Modified Versions, may be sold by itself.

2) Original or Modified Versions of the Font Software may be bundled,
redistributed and/or sold with any software, provided that each copy
contains the above copyright notice and this license. These can be
included either as stand-alone text files, human-readable headers or
in the appropriate machine-readable metadata fields within text or
binary files as long as those fields can be easily viewed by the user.

3) No Modified Version of the Font Software may use the Reserved Font
Name(s) unless explicit written permission is granted by the corresponding
Copyright Holder. This restriction only applies to the primary font name as
presented to the users.

4) The name(s) of the Copyright Holder(s) or the Author(s) of the Font
Software shall not be used to promote, endorse or advertise any
Modified Version, except to acknowledge the contribution(s) of the
Copyright Holder(s) and the Author(s) or with their explicit written
permission.

5) The Font Software, modified or unmodified, in part or in whole,
must be distributed entirely under this license, and must not be
distributed under any other license. The requirement for fonts to
remain under this license does not apply to any document created
using the Font Software.

TERMINATION
This license becomes null and void if any of the above conditions are
not met.

DISCLAIMER
THE FONT SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO ANY WARRANTIES OF
MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT
OF COPYRIGHT, PATENT, TRADEMARK, OR OTHER RIGHT. IN NO EVENT SHALL THE
COPYRIGHT HOLDER BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
INCLUDING ANY GENERAL, SPECIAL, INDIRECT, INCIDENTAL, OR CONSEQUENTIAL
DAMAGES, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
FROM, OUT OF THE USE OR INABILITY TO USE THE FONT SOFTWARE OR FROM
OTHER DEALINGS IN THE FONT SOFTWARE."""
}
