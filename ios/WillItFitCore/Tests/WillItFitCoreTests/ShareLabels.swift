// Snapshot of Android boot_share_* labels; tests never read app/ at runtime.
import WillItFitCore

let shareLabels: [String: BootShareLabels] = [
  "values": BootShareLabels(
    fits: "Fits in %1$s",
    misses: "Does not fit in %1$s",
    diagonal: "Fits diagonally in %1$s",
    seatsDown: "Fits in %1$s with rear seats down",
    seatsDownDiagonal: "Fits diagonally in %1$s with rear seats down",
    spare: "%1$s to spare",
    over: "%1$s too big",
    signature: "Checked with Will It Fit"
  ),
  "values-de": BootShareLabels(
    fits: "Passt in %1$s",
    misses: "Passt nicht in %1$s",
    diagonal: "Passt diagonal in %1$s",
    seatsDown: "Passt in %1$s mit umgeklappten Rücksitzen",
    seatsDownDiagonal: "Passt diagonal in %1$s mit umgeklappten Rücksitzen",
    spare: "%1$s Platz übrig",
    over: "%1$s zu groß",
    signature: "Geprüft mit Will It Fit"
  ),
  "values-es": BootShareLabels(
    fits: "Cabe en %1$s",
    misses: "No cabe en %1$s",
    diagonal: "Cabe en diagonal en %1$s",
    seatsDown: "Cabe en %1$s con los asientos traseros abatidos",
    seatsDownDiagonal: "Cabe en diagonal en %1$s con los asientos traseros abatidos",
    spare: "%1$s de margen",
    over: "%1$s de más",
    signature: "Comprobado con Will It Fit"
  ),
  "values-fr": BootShareLabels(
    fits: "Rentre dans %1$s",
    misses: "Ne rentre pas dans %1$s",
    diagonal: "Rentre en diagonale dans %1$s",
    seatsDown: "Rentre dans %1$s avec les sièges arrière rabattus",
    seatsDownDiagonal: "Rentre en diagonale dans %1$s avec les sièges arrière rabattus",
    spare: "%1$s de marge",
    over: "%1$s de trop",
    signature: "Vérifié avec Will It Fit"
  ),
  "values-it": BootShareLabels(
    fits: "Entra in %1$s",
    misses: "Non entra in %1$s",
    diagonal: "Entra in diagonale in %1$s",
    seatsDown: "Entra in %1$s con i sedili posteriori abbattuti",
    seatsDownDiagonal: "Entra in diagonale in %1$s con i sedili posteriori abbattuti",
    spare: "%1$s di margine",
    over: "%1$s di troppo",
    signature: "Verificato con Will It Fit"
  ),
  "values-pt-rBR": BootShareLabels(
    fits: "Cabe em %1$s",
    misses: "Não cabe em %1$s",
    diagonal: "Cabe na diagonal em %1$s",
    seatsDown: "Cabe em %1$s com os bancos traseiros rebatidos",
    seatsDownDiagonal: "Cabe na diagonal em %1$s com os bancos traseiros rebatidos",
    spare: "%1$s de folga",
    over: "%1$s a mais",
    signature: "Verificado com Will It Fit"
  ),
]
