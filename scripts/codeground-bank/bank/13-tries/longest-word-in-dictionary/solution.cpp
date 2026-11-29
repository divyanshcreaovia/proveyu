struct Node { int ch[26]; bool word; };
vector<Node> t;
string best, cur;

void dfs(int u) {  // only walks through nodes that end a word
    if (cur.size() > best.size()) best = cur;  // letters are visited in order: the first longest is the smallest
    for (int c = 0; c < 26; c++) {
        int v = t[u].ch[c];
        if (v && t[v].word) { cur.push_back('a' + c); dfs(v); cur.pop_back(); }
    }
}

string solve(vector<string>& words) {
    t.assign(1, Node());
    memset(&t[0], 0, sizeof(Node));
    for (auto& w : words) {
        int u = 0;
        for (char c : w) {
            if (!t[u].ch[c - 'a']) {
                t[u].ch[c - 'a'] = t.size();
                t.push_back(Node());
                memset(&t.back(), 0, sizeof(Node));
            }
            u = t[u].ch[c - 'a'];
        }
        t[u].word = true;
    }
    best = ""; cur = "";
    dfs(0);
    return best;
}
