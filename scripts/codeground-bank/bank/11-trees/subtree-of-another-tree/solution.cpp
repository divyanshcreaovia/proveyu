// Serialize both trees in preorder with a null marker (values are tokens, so a match is a whole subtree), then look for subRoot's string in root's with KMP.
void ser(TreeNode* n, vector<int>& out) {
    if (!n) { out.push_back(INT_MIN); return; }
    out.push_back(n->val);
    ser(n->left, out);
    ser(n->right, out);
}

bool solve(TreeNode* root, TreeNode* subRoot) {
    vector<int> s, p;
    ser(root, s);
    ser(subRoot, p);
    int m = p.size();
    vector<int> fail(m, 0);
    for (int i = 1, k = 0; i < m; i++) {
        while (k && p[i] != p[k]) k = fail[k - 1];
        if (p[i] == p[k]) k++;
        fail[i] = k;
    }
    for (int i = 0, k = 0; i < (int)s.size(); i++) {
        while (k && s[i] != p[k]) k = fail[k - 1];
        if (s[i] == p[k]) k++;
        if (k == m) return true;
    }
    return false;
}
