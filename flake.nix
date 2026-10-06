{
  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs = { nixpkgs, ... }:
    let
      pkgs = import nixpkgs {
        system = "x86_64-linux";
        config = {
          allowUnfree = true;
          android_sdk.accept_license = true;
        };
      };
      # AGP installs its default build-tools on demand, which fails in the read-only Nix SDK.
      buildTools = "36.0.0";
      android = pkgs.androidenv.composeAndroidPackages {
        platformVersions = [ "37.0" ];
        buildToolsVersions = [ buildTools ];
        includeEmulator = false;
      };
      sdk = "${android.androidsdk}/libexec/android-sdk";
    in {
      devShells.x86_64-linux.default = pkgs.mkShell {
        packages = [
          pkgs.jdk21
          # Gradle runs on this JDK, so it is the one `jvmToolchain(21)` resolves to.
          (pkgs.gradle_9.override { java = pkgs.jdk21; })
          android.androidsdk
        ];
        ANDROID_HOME = sdk;
        # Overrides a host SDK path, such as the GitHub runner's; AGP fails when the two differ.
        ANDROID_SDK_ROOT = sdk;
        # AGP downloads a generic-Linux aapt2 that cannot run on NixOS; use the SDK's patched one.
        GRADLE_OPTS = "-Dorg.gradle.project.android.aapt2FromMavenOverride=${sdk}/build-tools/${buildTools}/aapt2";
      };
    };
}
