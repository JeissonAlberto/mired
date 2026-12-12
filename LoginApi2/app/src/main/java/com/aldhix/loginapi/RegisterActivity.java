package com.aldhix.loginapi;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import org.json.JSONException;
import org.json.JSONObject;

public class RegisterActivity extends AppCompatActivity {
    private EditText name, email, password, confirmation;
    private Button submit;
    private TextView status;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_register);
        setTitle("Crear cuenta");
        name = findViewById(R.id.etName);
        email = findViewById(R.id.etEmail);
        password = findViewById(R.id.etPassword);
        confirmation = findViewById(R.id.etConfirmation);
        status = findViewById(R.id.registerStatus);
        submit = findViewById(R.id.btnRegister);
        submit.setOnClickListener(view -> register());
        findViewById(R.id.btnClose).setOnClickListener(view -> finish());
    }

    private void register() {
        String person = name.getText().toString().trim();
        String address = email.getText().toString().trim();
        String pass = password.getText().toString();
        String repeat = confirmation.getText().toString();
        status.setText("");
        if (TextUtils.isEmpty(person)) { invalid(name, "Escribe tu nombre."); return; }
        if (!Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
            invalid(email, "Escribe un correo válido."); return;
        }
        if (pass.isEmpty()) { invalid(password, "Escribe una contraseña."); return; }
        if (!pass.equals(repeat)) { invalid(confirmation, "Las contraseñas no coinciden."); return; }
        String payload;
        try {
            JSONObject request = new JSONObject();
            request.put("name", person);
            request.put("email", address);
            request.put("password", pass);
            request.put("password_confirmation", repeat);
            payload = request.toString();
        } catch (JSONException ignored) {
            status.setText("No pudimos preparar el registro. Intenta de nuevo.");
            return;
        }

        submit.setEnabled(false);
        status.setText("Creando tu cuenta…");
        new Thread(() -> {
            Http http = new Http(this, getString(R.string.api_server) + "/register");
            http.setMethod("POST");
            http.setData(payload);
            http.send();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                submit.setEnabled(true);
                int code = http.getStatusCode();
                if (code == 200 || code == 201) {
                    status.setText("");
                    submit.setEnabled(false);
                    new AlertDialog.Builder(this).setTitle("Cuenta creada")
                        .setMessage("Ya puedes iniciar sesión.")
                        .setCancelable(false)
                        .setPositiveButton("Volver al inicio de sesión", (dialog, which) -> finish()).show();
                } else if (code == 422) {
                    status.setText("El servidor no aceptó los datos. Revisa el correo y la contraseña e intenta de nuevo.");
                } else {
                    status.setText("No se pudo confirmar el registro. Si se interrumpió la conexión, intenta iniciar sesión antes de enviarlo de nuevo.");
                }
            });
        }).start();
    }

    private static void invalid(EditText field, String message) {
        field.setError(message);
        field.requestFocus();
    }
}
