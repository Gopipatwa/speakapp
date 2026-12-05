# `:data:models`: Model files

Catalog from `models.json`. `ModelDownloader` resumes interrupted downloads, uses the Hugging Face token when one is needed, checks SHA-256 and unpacks archives. `ModelImporter` adds models from a file the user picks. `ModelStore` holds paths and disk use. `DeviceInfo` reports RAM, CPU, chip and ABI.
