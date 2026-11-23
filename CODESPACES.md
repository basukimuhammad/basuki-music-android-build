# Build using GitHub Codespaces

GitHub Actions is disabled on the account, so this repository includes a Codespaces development container. Codespaces is a separate product from Actions.

## Cost guardrails

- Choose the 2-core machine.
- Personal GitHub Free accounts include a monthly Codespaces compute and storage allowance. Check usage before creating a workspace.
- Do not add a payment method or increase the spending limit for this task.
- Stop the Codespace when finished. Delete it when the workspace is no longer needed.

## Start

1. Open this repository on GitHub.
2. Select Code, then Codespaces.
3. Create a Codespace on main using the configured devcontainer.
4. The post-create setup installs Java, Android SDK Build Tools, Apktool and JADX.

## Scope

This only prepares a Linux toolchain. It does not yet patch AlyaServer, rebuild the APK, or sign it. Those steps require inspecting the exact decompiled AlyaServer implementation first.

Source APK: input/Basuki_Music_v11.apk
