package restserver;

import battleship.Game;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import restserver.Dtos.ErrorResponse;
import restserver.Dtos.RegistrationRequest;
import restserver.Dtos.RegistrationResponse;
import restserver.Dtos.ShotPosition;
import restserver.Dtos.ShotRequest;
import restserver.Dtos.ShotResponse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GameControllerTest {

	private GameRegistry registry;
	private GameController controller;

	@BeforeEach
	void setUp() {
		registry = new GameRegistry();
		CallbackClient callbackClient = new CallbackClient() {
			@Override
			public boolean sendShots(GameSession session, List<battleship.IPosition> aiShots) {
				return true;
			}
		};
		controller = new GameController(registry, callbackClient, new AiShotStrategy());
	}

	@Test
	void registerRejectsInvalidCallbackUrls() {
		for (String callbackUrl : List.of(
				"isto-nao-e-url",
				"ftp://callback.example",
				"http:///missing-host")) {
			RegistrationRequest request = new RegistrationRequest();
			request.playerName = "Alice";
			request.callbackUrl = callbackUrl;

			ResponseEntity<?> response = controller.register(request);

			assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode(), callbackUrl);
			assertNotNull(((ErrorResponse) response.getBody()).error);
		}
	}

	@Test
	void registerRejectsNullRequest() {
		ResponseEntity<?> response = controller.register(null);

		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
	}

	@Test
	void registerAcceptsValidCallbackUrl() {
		RegistrationRequest request = new RegistrationRequest();
		request.playerName = "Alice";
		request.callbackUrl = "https://callback.example/game";

		ResponseEntity<?> response = controller.register(request);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		RegistrationResponse body = (RegistrationResponse) response.getBody();
		assertNotNull(body);
		assertEquals("REGISTERED", body.status);
		assertEquals(Game.NUMBER_SHOTS, body.shotsPerTurn);
		assertNotNull(registry.getSession(body.gameId));
	}

	@Test
	void receiveShotsRejectsNullRequest() {
		String gameId = createGame();

		ResponseEntity<?> response = controller.receiveShots(gameId, null);

		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
	}

	@Test
	void receiveShotsRejectsNullShotEntry() {
		String gameId = createGame();
		ShotRequest request = shots(null, "B", "C");

		ResponseEntity<?> response = controller.receiveShots(gameId, request);

		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
		assertEquals("Shot entry cannot be null", ((ErrorResponse) response.getBody()).error);
	}

	@Test
	void receiveShotsRejectsMultiCharacterRow() {
		String gameId = createGame();
		ShotRequest request = shots("A1", "B", "C");

		ResponseEntity<?> response = controller.receiveShots(gameId, request);

		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
	}

	@Test
	void receiveShotsRejectsRowOutsideBoard() {
		String gameId = createGame();
		ShotRequest request = shots("Z", "B", "C");

		ResponseEntity<?> response = controller.receiveShots(gameId, request);

		assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
	}

	@Test
	void receiveShotsAcceptsValidPositions() {
		String gameId = createGame();
		ShotRequest request = shots("A", "B", "C");

		ResponseEntity<?> response = controller.receiveShots(gameId, request);

		assertEquals(HttpStatus.OK, response.getStatusCode());
		ShotResponse body = (ShotResponse) response.getBody();
		assertNotNull(body);
		assertEquals(Game.NUMBER_SHOTS, body.results.size());
	}

	private String createGame() {
		RegistrationResponse response = (RegistrationResponse) controller.register(registrationRequest()).getBody();
		assertNotNull(response);
		return response.gameId;
	}

	private RegistrationRequest registrationRequest() {
		RegistrationRequest request = new RegistrationRequest();
		request.playerName = "Alice";
		request.callbackUrl = "https://callback.example";
		return request;
	}

	private ShotRequest shots(String firstRow, String secondRow, String thirdRow) {
		ShotRequest request = new ShotRequest();
		request.shots = new ArrayList<>(Arrays.asList(
				shot(firstRow, 1),
				shot(secondRow, 2),
				shot(thirdRow, 3)));
		return request;
	}

	private ShotPosition shot(String row, int column) {
		if (row == null) {
			return null;
		}
		ShotPosition shot = new ShotPosition();
		shot.row = row;
		shot.column = column;
		return shot;
	}
}
