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

`python tools/check_licenses.py` checks the program license, source notices and loader metadata. Pass the final JARs as additional arguments to inspect their contents. Follow the [release checklist](../docs/licensing/RELEASE.md) for matching source and dependencies. All checks are read-only.
