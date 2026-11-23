{ pkgs }: {
  deps = [
    pkgs.jdk17_headless
    pkgs.curl
    pkgs.wget
    pkgs.unzip
    pkgs.zip
    pkgs.git
    pkgs.python3
    pkgs.openssl
    pkgs.file
    pkgs.which
    pkgs.gnutar
    pkgs.gzip
    pkgs.jq
  ];
}
