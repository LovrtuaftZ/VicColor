# Development tools

## Frame inspector

Open [the local viewer](frame-inspector/index.html) in a browser. Use `/vicpreview profile 30` in VicColor 1.7.0 or later on Fabric 26.1.2, then drop the resulting `logs/viccolor-frames-*.tsv` file onto the page. No server, installation or network connection is needed. Pin a filtered recording to compare it with another file or another scene. The two initial examples use synthetic data.

## Local utilities

The CV particle command converter and other local utilities are in:

```
../粒子模组-local/tools/
```

Converter documentation: `../粒子模组-local/docs/tools/`

## License checks

`python tools/check_licenses.py` checks release metadata against the current source tree. Add one or more installable JAR paths to inspect the embedded notices. The [2.1.0 migration guide](../docs/licensing/RELEASE.md) covers the one-time dry run and source notices. No license change or publication occurs during a check.
