# Car catalogue shared by the website and the apps

`cars.json` lists every car of the Will It Fit website (`thomasgorisse.github.io`, `willitfit/data/cars/`),
so a user can find their own car by name in the app. Regenerate it after the website's data changes:

    python3 tools/import_cars.py ../thomasgorisse.github.io/willitfit/data/cars

Each car carries, per figure, its value in centimetres, whether it is an estimate, and its source
(name and link). A figure the website does not know is absent: the app must not invent it (use its
documented typical fallback and say so). Removing a source on the website and regenerating this file
removes it from the apps at their next release.
