TreeNode* solve(TreeNode* root, int val) {
    if (!root) return new TreeNode(val);
    if (val < root->val) root->left = solve(root->left, val);
    else root->right = solve(root->right, val);
    return root;
}
