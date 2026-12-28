# guidelines
- if you want to add a feature, ideally reach out with issues (or over discord @microwavedram) first so you don't end up submitting a pr i won't merge.

there are certain things i won't instantly merge either:
- new versions
- dedicated server functionality
- features specific to specific servers / projects

i'm looking to keep openboatutils updated to the most recent version, development for this will occour on dev branch.

# hard rules & other
i have rules for myself that openboatutils *must* follow, which you also need to account for when making contributions:
- *never* do any modifications from vanilla unless the server has sent a packet wanting this behaviour. this involves making sure that, if you add or change a setting, it properly resets, and that it's default behaviour matches vanilla.
- modifications have to work and be tested on every supported minecraft version. at current this means you need to make your modification for all versions from 1.21.3 to 26.4. the exception to this rule is modifications intended to make new versions behave like older ones, like interpolation compatibility, where the old versions already have the expected behaviour, these do not need implementations on those versions but still need testing.

this is open source software and i can't really tell you what not to do if you decide to fork, but please read the forking section below.

# forking
i make some opinionated decisions about how openboatutils should be, you are free to fork the project if you disagree but to avoid degrading compatibility please do not use the name openboatutils or the packet channel identifier `openboatutils:*`. if you do this then the server will be unable to differentiate between which mod the client actually has installed and potentially lead to abusable differences in behaviours that the server would be unaware of. bumping the version identifier would not be enough because i am not going to intentionally step around version IDs that you use, they are all reserved for openboatutils.

this does not apply for forks you intend to merge back in to this repository, but please don't release builds for those either, because you potentially create version IDs that are ambiguous by doing that.

TLDR: please don't distribute unofficial builds under the official `openeboatutils` namespace
