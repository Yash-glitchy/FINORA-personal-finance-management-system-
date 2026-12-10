package com.finora.ui;

import com.finora.dao.SettingsDAO;
import com.finora.model.BaseUser;
import com.finora.security.DemoCredentials;
import com.finora.service.AuthService;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.Consumer;

final class AuthPanel extends JPanel {
    private final CardLayout flow=new CardLayout();private final JPanel forms=new JPanel(flow);private final AuthService auth;private final SettingsDAO settings;private final Consumer<BaseUser> onLogin;private JTextField loginEmail;private JPasswordField loginPassword;private JLabel status;
    AuthPanel(AuthService auth,SettingsDAO settings,Consumer<BaseUser> onLogin){super(new GridBagLayout());this.auth=auth;this.settings=settings;this.onLogin=onLogin;setBackground(SwingUi.BG);buildLogin();buildRegister();forms.setOpaque(false);GridBagConstraints c=new GridBagConstraints();c.gridx=0;c.gridy=0;c.insets=new Insets(0,20,0,20);add(forms,c);flow.show(forms,"login");}
    private JPanel shell(String eyebrow,String title,String subtitle){JPanel box=new JPanel();box.setBackground(SwingUi.PANEL);box.setBorder(new EmptyBorder(34,38,34,38));box.setLayout(new BoxLayout(box,BoxLayout.Y_AXIS));JLabel brand=SwingUi.label("FINORA  /  FINANCE");brand.setForeground(SwingUi.GREEN);brand.setFont(SwingUi.MEDIUM);box.add(brand);box.add(Box.createVerticalStrut(22));JLabel h=SwingUi.pageTitle(title);h.setAlignmentX(LEFT_ALIGNMENT);box.add(h);box.add(Box.createVerticalStrut(8));JLabel sub=SwingUi.muted(subtitle);box.add(sub);box.add(Box.createVerticalStrut(25));return box;}
    private void buildLogin(){
        JPanel box=shell("","Welcome back","Sign in to your in-memory finance workspace.");
        box.setPreferredSize(new Dimension(430,610));
        loginEmail=new JTextField(24);
        loginPassword=new JPasswordField(24);
        field(box,"Email address",loginEmail);
        field(box,"Password",loginPassword);

        status=SwingUi.muted("Demo-only password for both accounts: password");
        status.setAlignmentX(LEFT_ALIGNMENT);
        box.add(status);
        box.add(Box.createVerticalStrut(7));
        JTextArea credentials=new JTextArea(
                "ADMIN\nEmail: "+DemoCredentials.adminEmail()
                        +"\nPassword: "+DemoCredentials.adminPassword()
                        +"\n\nUSER\nEmail: "+DemoCredentials.userEmail()
                        +"\nPassword: "+DemoCredentials.userPassword());
        credentials.setEditable(false);
        credentials.setFocusable(true);
        credentials.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));
        credentials.setBackground(SwingUi.PANEL2);
        credentials.setForeground(SwingUi.TEXT);
        credentials.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(SwingUi.LINE),new EmptyBorder(9,11,9,11)));
        credentials.setAlignmentX(LEFT_ALIGNMENT);
        credentials.setPreferredSize(new Dimension(354,126));
        credentials.setMaximumSize(new Dimension(Integer.MAX_VALUE,126));
        credentials.setToolTipText("Select and copy a demo email or password.");
        box.add(credentials);
        box.add(Box.createVerticalStrut(13));

        JButton signIn=SwingUi.button("Sign in",true);
        signIn.setAlignmentX(LEFT_ALIGNMENT);
        signIn.addActionListener(e->login());
        box.add(signIn);
        box.add(Box.createVerticalStrut(9));
        JButton register=SwingUi.button("Create an account",false);
        register.setAlignmentX(LEFT_ALIGNMENT);
        register.addActionListener(e->flow.show(forms,"register"));
        box.add(register);
        forms.add(box,"login");
    }
    private void buildRegister(){JPanel box=shell("","Create account","Your records stay in memory for this run only.");box.setPreferredSize(new Dimension(460,550));JTextField name=new JTextField(24),email=new JTextField(24);JPasswordField password=new JPasswordField(24);JComboBox<String> currency=new JComboBox<>(settings.supportedCurrencies().toArray(String[]::new));field(box,"Full name",name);field(box,"Email address",email);field(box,"Password (8+ chars, upper/lower/number)",password);field(box,"Preferred currency",currency);JButton create=SwingUi.button("Register",true);create.setAlignmentX(LEFT_ALIGNMENT);create.addActionListener(e->{try{BaseUser u=auth.register(name.getText(),email.getText(),new String(password.getPassword()),String.valueOf(currency.getSelectedItem()));onLogin.accept(u);}catch(RuntimeException ex){SwingUi.error(this,ex);}});box.add(Box.createVerticalStrut(15));box.add(create);JButton back=SwingUi.button("Back to sign in",false);back.setAlignmentX(LEFT_ALIGNMENT);back.addActionListener(e->flow.show(forms,"login"));box.add(Box.createVerticalStrut(8));box.add(back);forms.add(box,"register");}
    private void field(JPanel p,String title,JComponent input){JLabel l=SwingUi.muted(title);l.setAlignmentX(LEFT_ALIGNMENT);p.add(l);p.add(Box.createVerticalStrut(5));input.setMaximumSize(new Dimension(Integer.MAX_VALUE,38));input.setPreferredSize(new Dimension(350,38));input.setFont(SwingUi.BODY);input.setBackground(SwingUi.PANEL2);input.setForeground(SwingUi.TEXT);input.setBorder(new EmptyBorder(6,10,6,10));input.setAlignmentX(LEFT_ALIGNMENT);p.add(input);p.add(Box.createVerticalStrut(14));}
    private void login(){try{onLogin.accept(auth.login(loginEmail.getText(),new String(loginPassword.getPassword())));}catch(RuntimeException ex){SwingUi.error(this,ex);}}
    void reset(){loginPassword.setText("");}
}
