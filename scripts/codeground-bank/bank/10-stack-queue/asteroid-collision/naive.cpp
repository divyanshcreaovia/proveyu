// resolve the first meeting pair, then scan again from the start
vector<int> solve(vector<int>& asteroids) {
    vector<int> a = asteroids;
    bool changed = true;
    while (changed) {
        changed = false;
        for (size_t i = 0; i + 1 < a.size(); i++) {
            if (a[i] > 0 && a[i + 1] < 0) {
                int l = a[i], r = -a[i + 1];
                if (l == r) a.erase(a.begin() + i, a.begin() + i + 2);
                else if (l > r) a.erase(a.begin() + i + 1);
                else a.erase(a.begin() + i);
                changed = true;
                break;
            }
        }
    }
    return a;
}
