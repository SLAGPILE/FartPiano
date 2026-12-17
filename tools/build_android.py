"""Dependency-free Android build. Run from the repository root with Python 3.10+."""
from pathlib import Path
import argparse
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile

root = Path(__file__).resolve().parents[1]
sdk = Path(os.environ["ANDROID_HOME"])
jdk = Path(os.environ["JAVA_HOME"]) / "bin"
build = sdk / "build-tools/36.0.0"
api = sdk / "platforms/android-36/android.jar"
android = root / "android"
out = root / "build"
out.mkdir(exist_ok=True)
win = sys.platform == "win32"
ext = ".exe" if win else ""

def run(*args):
    subprocess.run([str(s) for s in args], cwd=root, check=True)

def java(main, jar, *args):
    run(jdk / ("java"+ext), "-cp", build / "lib" / jar, main, *args)

def signer(*args):
    run(jdk / ("java"+ext), "-jar", build / "lib/apksigner.jar", *args)

def assemble(temp, sign):
    resources=temp/"res"
    shutil.copytree(android/"res",resources)
    (resources/"drawable-nodpi").mkdir(exist_ok=True)
    shutil.copyfile(root/"assets/Porcelain.png",resources/"drawable-nodpi/porcelain.png")
    shutil.copyfile(root/"docs/icon-512.png",resources/"drawable-nodpi/launcher_art.png")
    assets=temp/"assets"
    assets.mkdir()
    shutil.copyfile(root/"assets/bank.bin",assets/"bank.bin")
    # Make packaged text independent of Git's platform-specific checkout settings.
    for f in ("demo/score.csv","licenses/SAMPLES.txt","LICENSE"):
        source=root/f
        (assets/source.name).write_bytes(source.read_text(encoding="utf-8").encode("utf-8"))
    aapt = build / ("aapt2"+ext)
    run(aapt,"compile","--dir",resources,"-o",temp/"resources.zip")
    apk = temp/"base.apk"
    run(aapt,"link","-o",apk,"-I",api,"--manifest",android/"AndroidManifest.xml",
        "--java",temp/"generated","-A",assets,"-0","bin",temp/"resources.zip")
    classes=temp/"classes"
    classes.mkdir()
    src=sorted((android/"src").rglob("*.java"))+sorted((temp/"generated").rglob("*.java"))
    run(jdk/("javac"+ext),"-encoding","UTF-8","--release","8","-g:none","-classpath",api,"-d",classes,*src)
    java("com.android.tools.r8.D8","d8.jar","--release","--min-api","26","--lib",api,
        "--output",temp,*sorted(classes.rglob("*.class")))
    with zipfile.ZipFile(apk,"a",compression=zipfile.ZIP_DEFLATED) as z:
        z.write(temp/"classes.dex","classes.dex")
    aligned=temp/"aligned.apk"
    run(build/("zipalign"+ext),"-p","-f","4",apk,aligned)
    if not sign:
        result=out/"FartPiano-unsigned.apk"
        shutil.copyfile(aligned,result)
        print("Unsigned package:",result.name)
        return
    key=Path(os.environ["FARTPIANO_KEYSTORE"]).resolve(strict=True)
    if key.is_relative_to(root):
        raise ValueError("Keep signing keys outside the checkout")
    result=temp/"FartPiano.apk"
    signer("sign","--ks",key,"--ks-type",os.environ.get("FARTPIANO_KEY_TYPE","PKCS12"),
           "--ks-key-alias",os.environ["FARTPIANO_ALIAS"],"--ks-pass","env:FARTPIANO_PASSWORD",
           "--key-pass","env:FARTPIANO_PASSWORD","--v4-signing-enabled","false","--out",result,aligned)
    signer("verify","--verbose","--print-certs",result)
    run(build/("zipalign"+ext),"-c","4",result)
    shutil.copyfile(result,out/result.name)

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("--sign",action="store_true")
    with tempfile.TemporaryDirectory(dir=out) as work:
        assemble(Path(work),parser.parse_args().sign)
