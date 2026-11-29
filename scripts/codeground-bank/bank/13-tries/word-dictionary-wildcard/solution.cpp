vector<array<int, 26>> ch;
vector<bool> endHere;

bool match(int node, const string& w, int i) {
    if (i == (int)w.size()) return endHere[node];
    if (w[i] != '.') {
        int nx = ch[node][w[i] - 'a'];
        return nx && match(nx, w, i + 1);
    }
    for (int c = 0; c < 26; c++)
        if (ch[node][c] && match(ch[node][c], w, i + 1)) return true;
    return false;
}

vector<string> solve(vector<string>& ops) {
    ch.assign(1, array<int, 26>());
    ch[0].fill(0);
    endHere.assign(1, false);
    vector<string> out;
    for (auto& t : ops) {
        string w = t.substr(2);
        if (t[0] == 'a') {
            int node = 0;
            for (char c : w) {
                if (!ch[node][c - 'a']) {
                    ch[node][c - 'a'] = ch.size();
                    ch.push_back(array<int, 26>());
                    ch.back().fill(0);
                    endHere.push_back(false);
                }
                node = ch[node][c - 'a'];
            }
            endHere[node] = true;
        } else {
            out.push_back(match(0, w, 0) ? "true" : "false");
        }
    }
    return out;
}
