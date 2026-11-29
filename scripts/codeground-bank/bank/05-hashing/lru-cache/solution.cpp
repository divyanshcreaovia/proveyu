vector<int> solve(vector<vector<int>>& ops) {
    // doubly linked list over key slots: node K (keys 0..10^5) and a sentinel at index K; head side = most recent
    const int K = 100001;
    int cap = ops[0][0], size = 0;
    vector<int> prv(K + 1), nxt(K + 1), val(K + 1);
    vector<char> in(K + 1, 0);
    prv[K] = nxt[K] = K;
    auto unlink = [&](int x) { nxt[prv[x]] = nxt[x]; prv[nxt[x]] = prv[x]; };
    auto front = [&](int x) { nxt[x] = nxt[K]; prv[x] = K; prv[nxt[K]] = x; nxt[K] = x; };
    vector<int> out;
    for (size_t i = 1; i < ops.size(); i++) {
        int key = ops[i][1];
        if (ops[i][0] == 1) {
            if (in[key]) unlink(key);
            else {
                if (size == cap) { int old = prv[K]; unlink(old); in[old] = 0; size--; }
                in[key] = 1; size++;
            }
            val[key] = ops[i][2];
            front(key);
        } else if (in[key]) {
            unlink(key); front(key);
            out.push_back(val[key]);
        } else out.push_back(-1);
    }
    return out;
}
