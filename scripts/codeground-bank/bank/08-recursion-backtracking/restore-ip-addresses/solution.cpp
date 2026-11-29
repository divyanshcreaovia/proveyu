static bool okPart(const string& p) {
    if (p.empty() || p.size() > 3) return false;
    if (p.size() > 1 && p[0] == '0') return false;
    return stoi(p) <= 255;
}

vector<string> solve(string s) {
    vector<string> out;
    int n = s.size();
    for (int a = 1; a <= 3; a++)
        for (int b = 1; b <= 3; b++)
            for (int c = 1; c <= 3; c++) {
                int d = n - a - b - c;
                if (d < 1 || d > 3) continue;
                string p1 = s.substr(0, a), p2 = s.substr(a, b), p3 = s.substr(a + b, c), p4 = s.substr(a + b + c);
                if (okPart(p1) && okPart(p2) && okPart(p3) && okPart(p4)) out.push_back(p1 + "." + p2 + "." + p3 + "." + p4);
            }
    sort(out.begin(), out.end());
    return out;
}
