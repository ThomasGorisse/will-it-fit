// A second opinion on "does it fit?", written without the app's formulas.
//
// The app answers with closed formulas and sweeps (fit/*.kt, WillItFitCore). This program places the
// object by its corners in the plan, and for a lift looks for a real way in, position by position.
// testdata/verdicts.txt holds its answers: SharedVerdictsTest, on Android and on iOS, fails when the
// app says "it fits" where this says it cannot.
//
//   clang++ -O2 -std=c++17 tools/verdicts/oracle.cpp -o oracle
//   ./oracle <seed> <door> <hall> <stairs> <boot> <lift>      (how many cases of each)
//
// One line per case: space, unit, object (width, depth, height), passage, then
//   possible: 1 yes, 0 no, 2 at the limit, within a hundredth of a millimetre
//   legs: whole units of legs to take off to turn a no into a yes, 0 when it fits, -1 when none do
// What is modelled, and no more: an object carried level (tilted along a flight), as the app says.
#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <functional>
#include <random>
#include <string>
#include <vector>
using namespace std;
using V = vector<double>;
const double EPS = 0.001;  // cm: what a Float loses, never what a person sees.
struct P { double x, y; };

/// The rectangle p × q turned by `t` radians, its lowest and leftmost points on both axes.
static vector<P> corners(double p, double q, double t) {
  P u{cos(t), sin(t)}, v{-sin(t), cos(t)};
  vector<P> c{{0, 0}, {p * u.x, p * u.y}, {p * u.x + q * v.x, p * u.y + q * v.y}, {q * v.x, q * v.y}};
  double x = 1e9, y = 1e9;
  for (auto& a : c) x = min(x, a.x), y = min(y, a.y);
  for (auto& a : c) a.x -= x, a.y -= y;
  return c;
}
static double cross(P a, P b, P c) { return (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x); }

/// Around a right-angle turn: the outer walls are the axes, the inner corner is (a, b). Pushed into the
/// outer corner at every angle, the object must leave the inner corner outside of it.
static bool turns(double p, double q, double a, double b) {
  if (p > q) swap(p, q);
  if (p > a || p > b) return false;
  for (int i = 1; i < 36000; i++) {
    // Its long side spans the two outer walls and faces the inner corner.
    auto c = corners(p, q, i * M_PI / 72000);
    bool inside = true;
    for (int k = 0; k < 4; k++) inside = inside && cross(c[k], c[(k + 1) % 4], {a, b}) > 0;
    if (inside) return false;
    for (int k = 0; k < 4; k++) {
      // No edge may run through the quadrant past the inner corner.
      P s = c[k], e = c[(k + 1) % 4];
      double t0 = 0, t1 = 1;
      auto clip = [&](double from, double to, double limit) {
        double d = to - from;
        if (fabs(d) < 1e-12) { if (from <= limit) t1 = -1; return; }
        double t = (limit - from) / d;
        if (d > 0) t0 = max(t0, t); else t1 = min(t1, t);
      };
      clip(s.x, e.x, a); clip(s.y, e.y, b);
      if (t1 - t0 > 1e-9) return false;
    }
  }
  return true;
}

/// A fixed heading, pushed straight in: its shadow must clear `width` and its depth `length`.
static bool slidesIn(double p, double q, double width, double length) {
  auto gap = [&](double deg) {
    double x = 0, y = 0;
    for (auto& c : corners(p, q, deg * M_PI / 180)) x = max(x, c.x), y = max(y, c.y);
    return min(width - x, length - y);
  };
  double best = -1e9, at = 0;
  for (int i = 0; i <= 1800; i++) if (double g = gap(i * .05); g > best) best = g, at = i * .05;
  double lo = max(0., at - .05), hi = min(90., at + .05);
  for (int i = 0; i < 60; i++) {
    double m1 = lo + (hi - lo) / 3, m2 = hi - (hi - lo) / 3;
    if (gap(m1) < gap(m2)) lo = m1; else hi = m2;
  }
  return max(best, gap((lo + hi) / 2)) >= 0;
}

/// Is there a way into a cabin w × d through the opening [g0, g1] of its front wall (y = 0)? For each
/// distance and heading the free sideways positions are one interval; neighbours whose intervals meet are
/// connected. The object is shrunk by what half a step can move it, so a real way in is never missed: a no
/// is certain, a yes may be up to `step` too kind.
static bool entersFrom(double p, double q, double w, double d, double g0, double g1, double step) {
  double r = hypot(p, q) / 2;
  int turnsN = max(180, (int)ceil(M_PI * r / step));
  double dt = M_PI / turnsN, slack = step / 2 + r * dt / 2;
  p -= 2 * slack; q -= 2 * slack;
  if (p <= 0 || q <= 0) return true;
  int ny = (int)ceil((2 * r + d) / step) + 2;
  vector<float> lo(ny * turnsN), hi(ny * turnsN);
  vector<char> goal(ny * turnsN);
  for (int j = 0; j < turnsN; j++) {
    double t = j * dt; P u{cos(t), sin(t)}, v{-sin(t), cos(t)}; P c[4];
    int sx[4] = {-1, 1, 1, -1}, sy[4] = {-1, -1, 1, 1};
    for (int k = 0; k < 4; k++) c[k] = {sx[k] * p / 2 * u.x + sy[k] * q / 2 * v.x, sx[k] * p / 2 * u.y + sy[k] * q / 2 * v.y};
    for (int i = 0; i < ny; i++) {
      double y = -r + i * step, inMin = 1e9, inMax = -1e9, cutMin = 1e9, cutMax = -1e9, top = -1e9, low = 1e9;
      for (int k = 0; k < 4; k++) {
        P a = c[k], b = c[(k + 1) % 4]; a.y += y; b.y += y;
        top = max(top, a.y); low = min(low, a.y);
        if (a.y > 0) inMin = min(inMin, a.x), inMax = max(inMax, a.x);
        if ((a.y > 0) != (b.y > 0)) {
          double x = a.x + (b.x - a.x) * (0 - a.y) / (b.y - a.y);
          cutMin = min(cutMin, x); cutMax = max(cutMax, x);
          inMin = min(inMin, x); inMax = max(inMax, x);
        }
      }
      double L = -1e6, U = 1e6;
      if (top > d) L = 1, U = 0;
      else {
        if (inMax > -1e8) L = max(L, -inMin), U = min(U, w - inMax);
        if (cutMax > -1e8) L = max(L, g0 - cutMin), U = min(U, g1 - cutMax);
      }
      int n = i * turnsN + j;
      lo[n] = L; hi[n] = U; goal[n] = low >= 0 && L <= U;
    }
  }
  vector<char> seen(ny * turnsN); vector<int> todo;
  for (int j = 0; j < turnsN; j++) if (lo[j] <= hi[j]) todo.push_back(j), seen[j] = 1;
  while (!todo.empty()) {
    int n = todo.back(); todo.pop_back();
    if (goal[n]) return true;
    int i = n / turnsN, j = n % turnsN;
    for (int di = -1; di <= 1; di++) for (int dj = -1; dj <= 1; dj++) {
      int ii = i + di, jj = (j + dj + turnsN) % turnsN;  // Half a turn is the same rectangle.
      if (ii < 0 || ii >= ny) continue;
      int m = ii * turnsN + jj;
      if (!seen[m] && max(lo[n], lo[m]) <= min(hi[n], hi[m])) seen[m] = 1, todo.push_back(m);
    }
  }
  return false;
}
double STEP = 0.25;
static bool enters(double p, double q, double door, double w, double d) {
  door = min(door, w);
  if (min(p, q) > door) return false;
  if ((p <= door && q <= d) || (q <= door && p <= d)) return true;  // Straight in.
  if (!slidesIn(p, q, w, d)) return false;                           // No room for it once inside.
  // Nobody says where the door is: against a side wall, in the middle, or in between.
  for (double at : {0., .5, .25}) {
    double g0 = (w - door) * at;
    if (!entersFrom(p, q, w, d, g0, g0 + door, STEP)) return false;
  }
  return true;
}

/// Each side up in turn; the two others are the footprint, either way round.
static bool any(const V& o, function<bool(double, double, double)> f) {
  return f(o[2], o[0], o[1]) || f(o[1], o[0], o[2]) || f(o[0], o[1], o[2]);
}
static bool possible(const string& s, V o, const V& k, double kinder) {
  for (double& x : o) x -= kinder;
  if (s == "door") return any(o, [&](double up, double p, double q) { return up <= k[1] && min(p, q) <= k[0]; });
  if (s == "hall") return any(o, [&](double up, double p, double q) { return up <= k[2] && turns(p, q, k[0], k[1]); });
  if (s == "boot") return any(o, [&](double up, double p, double q) {
    return up <= min(k[1], k[4]) && (slidesIn(p, q, min(k[0], k[3]), k[2]) || (k[5] > 0 && slidesIn(p, q, min(k[0], k[3]), k[5])));
  });
  if (s == "lift") return any(o, [&](double up, double p, double q) { return up <= min(k[1], k[4]) && enters(p, q, k[0], k[2], k[3]); });
  // Stairs: resting on the noses, its upper edge must stay under a ceiling parallel to the flight.
  double slope = k[2] / k[3], pitch = atan2(k[2], k[3]);
  return any(o, [&](double up, double p, double q) {
    P top{-up * sin(pitch), up * cos(pitch)};
    if (top.y > top.x * slope + k[1]) return false;
    if (min(p, q) > k[0]) return false;
    return k[4] == 0 || (up <= k[1] && turns(p, q, k[0], k[0]));
  });
}

mt19937_64 rng;
static double between(double a, double b) { return uniform_real_distribution<double>(a, b)(rng); }
static bool chance(double p) { return between(0, 1) < p; }

int main(int argc, char** argv) {
  if (argc < 7) return 1;
  rng.seed(atoll(argv[1]));
  const char* names[] = {"door", "hall", "stairs", "boot", "lift"};
  for (int s = 0; s < 5; s++) for (int n = atoi(argv[2 + s]); n > 0; n--) {
    string space = names[s];
    bool inch = n % 3 == 0;
    double by = inch ? 2.54 : 1;
    // Lengths as people type them: whole, or to the tenth.
    auto typed = [&](double cm) { double v = cm / by; return chance(.6) ? round(v) : round(v * 10) / 10; };
    V o{typed(between(25, 260)), typed(between(20, 130)), typed(between(20, 230))};
    V k;
    if (space == "door") k = {typed(between(55, 130)), typed(between(180, 230))};
    if (space == "hall") k = {typed(between(65, 180)), typed(between(60, 180)), typed(between(200, 270))};
    if (space == "stairs") k = {typed(between(60, 130)), typed(between(170, 240)), typed(between(13, 22)), typed(between(20, 34)), double(chance(.5))};
    if (space == "boot") {
      k = {typed(between(80, 125)), typed(between(50, 95)), typed(between(60, 120)), typed(between(80, 120)), typed(between(40, 95)), 0};
      if (chance(.5)) k[5] = k[2] + typed(between(20, 90));
      for (double& x : o) x = max(1., typed(x * by * .6));
    }
    if (space == "lift") k = {typed(between(65, 130)), typed(between(190, 225)), typed(between(80, 200)), typed(between(90, 240)), typed(between(200, 240))};
    auto cm = [&](V v, bool flag = false) { for (size_t i = 0; i < v.size(); i++) if (!(flag && i == 4)) v[i] *= by; return v; };
    V kc = cm(k, space == "stairs");
    // Two cases in three stand at the limit: one side is brought to where the answer changes.
    if (n % 3 != 1) {
      int side = (int)between(0, 3);
      double lo = 5 / by, hi = 300 / by;
      auto at = [&](double v) { V t = o; t[side] = v; return possible(space, cm(t), kc, 0); };
      STEP = 1;
      if (at(lo) && !at(hi)) {
        for (int i = 0; i < (space == "lift" ? 8 : 16); i++) { double m = (lo + hi) / 2; (at(m) ? lo : hi) = m; }
        double near = space == "lift" ? between(-4, 1) : chance(.5) ? 0 : between(-.6, .6);
        o[side] = max(1., round((lo + near) * 10) / 10);
      }
      STEP = 0.25;
    }
    V oc = cm(o);
    bool kind = possible(space, oc, kc, EPS), strict = space == "lift" ? kind : possible(space, oc, kc, -EPS);
    int legs = kind ? 0 : -1;
    if (!kind) for (int i = 1; i * by <= 25 && oc[2] - i * by >= 1; i++) {
      V t = oc; t[2] -= i * by;
      if (possible(space, t, kc, EPS)) { legs = i; break; }
    }
    printf("%s %s", space.c_str(), inch ? "in" : "cm");
    for (double v : o) printf(" %.10g", v);
    for (double v : k) printf(" %.10g", v);
    printf(" %d %d\n", kind ? (strict ? 1 : 2) : 0, legs);
  }
}
