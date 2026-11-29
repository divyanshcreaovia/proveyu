TreeNode* solve(TreeNode* root, int key) {
    if (!root) return nullptr;
    if (key < root->val) {
        root->left = solve(root->left, key);
    } else if (key > root->val) {
        root->right = solve(root->right, key);
    } else if (root->left && root->right) {
        TreeNode* s = root->right;
        while (s->left) s = s->left;
        root->val = s->val;
        root->right = solve(root->right, s->val);
    } else {
        return root->left ? root->left : root->right;
    }
    return root;
}
